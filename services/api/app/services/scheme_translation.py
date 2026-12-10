"""On-demand EN/HI/KN scheme translation with persistent disk and memory caching."""

import hashlib
import json
import re
import sqlite3
import threading
from concurrent.futures import ThreadPoolExecutor
from datetime import UTC, datetime
from http.client import HTTPException
from pathlib import Path
from typing import Any, Literal
from urllib.error import HTTPError
from urllib.request import Request, urlopen

from pydantic import ValidationError

from app.core.config import get_settings
from app.modules.ai.settings import GroqSettings
from app.modules.speech.settings import SpeechSettings

SupportedLang = Literal["en", "hi", "kn"]

_CACHE_DB_PATH = Path(__file__).resolve().parents[2] / "data" / "scheme_translations.sqlite3"
_MEM_CACHE: dict[tuple[str, str], str] = {}
_CACHE_LOCK = threading.RLock()
_READY_DB_PATH: Path | None = None

CATEGORY_TRANSLATIONS: dict[str, dict[str, str]] = {
    "Agriculture, Rural & Environment": {
        "hi": "कृषि, ग्रामीण और पर्यावरण",
        "kn": "ಕೃಷಿ, ಗ್ರಾಮೀಣ ಮತ್ತು ಪರಿಸರ",
    },
    "Banking, Financial Services and Insurance": {
        "hi": "बैंकिंग, वित्तीय सेवाएं और बीमा",
        "kn": "ಬ್ಯಾಂಕಿಂಗ್, ಹಣಕಾಸು ಸೇವೆಗಳು ಮತ್ತು ವಿಮೆ",
    },
    "Business & Entrepreneurship": {
        "hi": "व्यापार और उद्यमिता",
        "kn": "ವ್ಯಾಪಾರ ಮತ್ತು ಉದ್ಯಮಶೀಲತೆ",
    },
    "Education & Learning": {
        "hi": "शिक्षा और अध्ययन",
        "kn": "ಶಿಕ್ಷಣ ಮತ್ತು ಕಲಿಕೆ",
    },
    "Health & Wellness": {
        "hi": "स्वास्थ्य और कल्याण",
        "kn": "ಆರೋಗ್ಯ ಮತ್ತು ಕ್ಷೇಮ",
    },
    "Housing & Shelter": {
        "hi": "आवास और आश्रय",
        "kn": "ವಸತಿ ಮತ್ತು ಆಶ್ರಯ",
    },
    "Law & Justice": {
        "hi": "कानून और न्याय",
        "kn": "ಕಾನೂನು ಮತ್ತು ನ್ಯಾಯ",
    },
    "Public Safety": {
        "hi": "सार्वजनिक सुरक्षा",
        "kn": "ಸಾರ್ವಜನಿಕ ಸುರಕ್ಷತೆ",
    },
    "Science, IT & Communications": {
        "hi": "विज्ञान, आईटी और संचार",
        "kn": "ವಿಜ್ಞಾನ, ಐಟಿ ಮತ್ತು ಸಂವಹನ",
    },
    "Skills & Employment": {
        "hi": "कौशल और रोजगार",
        "kn": "ಕೌಶಲ್ಯ ಮತ್ತು ಉದ್ಯೋಗ",
    },
    "Social welfare & Empowerment": {
        "hi": "सामाजिक कल्याण और सशक्तिकरण",
        "kn": "ಸಾಮಾಜಿಕ ಕಲ್ಯಾಣ ಮತ್ತು ಸಬಲೀಕರಣ",
    },
    "Sports & Culture": {
        "hi": "खेल और संस्कृति",
        "kn": "ಕ್ರೀಡೆ ಮತ್ತು ಸಂಸ್ಕೃತಿ",
    },
    "Transport & Infrastructure": {
        "hi": "परिवहन और बुनियादी ढांचा",
        "kn": "ಸಾರಿಗೆ ಮತ್ತು ಮೂಲಸೌಕರ್ಯ",
    },
    "Travel & Tourism": {
        "hi": "यात्रा और पर्यटन",
        "kn": "ಪ್ರವಾಸ ಮತ್ತು ಪ್ರವಾಸೋದ್ಯಮ",
    },
    "Utility & Sanitation": {
        "hi": "उपयोगिता और स्वच्छता",
        "kn": "ಸೌಲಭ್ಯ ಮತ್ತು ನೈರ್ಮಲ್ಯ",
    },
    "Women and Child": {
        "hi": "महिला और बाल विकास",
        "kn": "ಮಹಿಳೆ ಮತ್ತು ಮಕ್ಕಳ ಅಭಿವೃದ್ಧಿ",
    },
}

_LANG_LABEL = {
    "hi": "simple, everyday Hindi (Devanagari script) easy for all citizens to read",
    "kn": "simple, everyday Kannada (Kannada script) easy for all citizens to read",
}
_SCRIPT_RE = {
    "hi": re.compile(r"[\u0900-\u097f]"),
    "kn": re.compile(r"[\u0c80-\u0cff]"),
}


def _has_target_script(text: str, lang: SupportedLang) -> bool:
    if lang == "en" or not text.strip():
        return True
    return bool(_SCRIPT_RE[lang].search(text))


def translate_category(category: str, lang: SupportedLang) -> str:
    if lang == "en":
        return category
    return CATEGORY_TRANSLATIONS.get(category, {}).get(lang, category)


def _source_digest(fields: dict[str, Any]) -> str:
    payload = json.dumps(fields, sort_keys=True, ensure_ascii=False, separators=(",", ":"))
    return hashlib.sha256(payload.encode("utf-8")).hexdigest()[:24]


def _ensure_cache_db() -> sqlite3.Connection | None:
    global _READY_DB_PATH
    if get_settings().app_env == "test":
        return None
    _CACHE_DB_PATH.parent.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(_CACHE_DB_PATH, timeout=5.0)
    if _READY_DB_PATH != _CACHE_DB_PATH:
        conn.execute("PRAGMA journal_mode=WAL")
        conn.execute("PRAGMA synchronous=NORMAL")
        conn.execute(
            """
            CREATE TABLE IF NOT EXISTS scheme_translations (
                cache_key TEXT PRIMARY KEY,
                lang TEXT NOT NULL,
                source_sha TEXT NOT NULL,
                payload_json TEXT NOT NULL,
                updated_at TEXT NOT NULL
            )
            """
        )
        conn.commit()
        _READY_DB_PATH = _CACHE_DB_PATH
    return conn


def _cache_get(cache_key: str, source_sha: str, lang: SupportedLang) -> dict[str, Any] | None:
    with _CACHE_LOCK:
        mem_key = (lang, cache_key)
        raw = _MEM_CACHE.get(mem_key)
        if raw is not None:
            parsed = json.loads(raw)
            if parsed.get("_sha") == source_sha:
                return dict(parsed["data"])
    conn = _ensure_cache_db()
    if conn is None:
        return None
    try:
        row = conn.execute(
            "SELECT source_sha, payload_json FROM scheme_translations WHERE cache_key = ?",
            (f"{lang}:{cache_key}",),
        ).fetchone()
        if row and row[0] == source_sha:
            data = json.loads(row[1])
            with _CACHE_LOCK:
                _MEM_CACHE[(lang, cache_key)] = json.dumps(
                    {"_sha": source_sha, "data": data}, ensure_ascii=False
                )
            return dict(data)
    except (sqlite3.Error, json.JSONDecodeError):
        return None
    finally:
        conn.close()
    return None


def _cache_set(cache_key: str, source_sha: str, lang: SupportedLang, data: dict[str, Any]) -> None:
    serialized_data = json.dumps(data, ensure_ascii=False, separators=(",", ":"))
    with _CACHE_LOCK:
        _MEM_CACHE[(lang, cache_key)] = json.dumps(
            {"_sha": source_sha, "data": data}, ensure_ascii=False, separators=(",", ":")
        )
    conn = _ensure_cache_db()
    if conn is None:
        return
    try:
        conn.execute(
            """
            INSERT INTO scheme_translations (cache_key, lang, source_sha, payload_json, updated_at)
            VALUES (?, ?, ?, ?, ?)
            ON CONFLICT(cache_key) DO UPDATE SET
                source_sha = excluded.source_sha,
                payload_json = excluded.payload_json,
                updated_at = excluded.updated_at
            """,
            (
                f"{lang}:{cache_key}",
                lang,
                source_sha,
                serialized_data,
                datetime.now(UTC).isoformat(),
            ),
        )
        conn.commit()
    except sqlite3.Error:
        pass
    finally:
        conn.close()


def _groq_key() -> tuple[str, str] | None:
    try:
        gs = GroqSettings()
    except ValidationError:
        return None
    if gs.api_key is None or not gs.api_key.get_secret_value().strip():
        return None
    return gs.api_key.get_secret_value().strip(), gs.model


def _sarvam_key() -> tuple[str, str] | None:
    try:
        ss = SpeechSettings()
    except ValidationError:
        return None
    if ss.api_key is None or not ss.api_key.get_secret_value().strip():
        return None
    return ss.api_key.get_secret_value().strip(), ss.translation_model


def _translate_json_with_groq(
    payload: dict[str, Any], lang: SupportedLang
) -> dict[str, Any] | None:
    creds = _groq_key()
    if creds is None:
        return None
    api_key, model = creds
    target_desc = _LANG_LABEL[lang]
    system_prompt = (
        f"You are an expert Indian government-scheme translator. Translate EVERY English string "
        f"value in the user's JSON into {target_desc}. Rules:\n"
        f"1. NEVER return English sentences untranslated. Every 'name', 'summary', 'benefits', "
        f"'eligibility', 'application', 'documents', 'answer', and 'excerpt' value MUST be in "
        f"the target script.\n"
        f"2. Keep the exact JSON keys and 'slug' values unchanged.\n"
        f"3. Keep numbers, ₹ amounts, percentages, URLs, and acronyms (AICTE, MSME, SC, ST, OBC, "
        f"BPL, OTP, JEE, NEET, PAN) clear.\n"
        f"4. Preserve 'Step 1:', 'Step 2:' prefixes (or localized Step labels) and period "
        f"separations.\n"
        f"5. Do NOT invent any scheme facts or policies. Return only valid JSON."
    )
    body: dict[str, Any] = {
        "model": model,
        "temperature": 0,
        "max_completion_tokens": 4096,
        "response_format": {"type": "json_object"},
        "messages": [
            {"role": "system", "content": system_prompt},
            {"role": "user", "content": json.dumps(payload, ensure_ascii=False)},
        ],
    }
    if model.startswith("openai/gpt-oss"):
        body["reasoning_effort"] = "low"
    req = Request(
        "https://api.groq.com/openai/v1/chat/completions",
        data=json.dumps(body).encode("utf-8"),
        method="POST",
        headers={
            "Content-Type": "application/json",
            "Authorization": f"Bearer {api_key}",
            "User-Agent": "SarkarSeva/2.0",
            "Accept": "application/json",
        },
    )
    try:
        with urlopen(req, timeout=20) as resp:
            raw = resp.read(256_000)
        parsed = json.loads(raw)
        choices = parsed.get("choices") or []
        if not choices:
            return None
        content = choices[0]["message"]["content"]
        result = json.loads(content)
        return result if isinstance(result, dict) else None
    except (OSError, HTTPException, HTTPError, ValueError, KeyError, IndexError, TypeError):
        return None


def _translate_text_with_sarvam(text: str, lang: SupportedLang) -> str | None:
    if not text.strip():
        return text
    creds = _sarvam_key()
    if creds is None:
        return None
    api_key, model = creds
    target_code = "hi-IN" if lang == "hi" else "kn-IN"
    req = Request(
        "https://api.sarvam.ai/translate",
        data=json.dumps(
            {
                "input": text[:2000],
                "source_language_code": "en-IN",
                "target_language_code": target_code,
                "model": model,
                "mode": "formal",
            }
        ).encode("utf-8"),
        headers={"Content-Type": "application/json", "api-subscription-key": api_key},
        method="POST",
    )
    try:
        with urlopen(req, timeout=15) as resp:
            raw = resp.read(32_000)
        translated = json.loads(raw).get("translated_text")
        if isinstance(translated, str) and translated.strip():
            return translated.strip()
    except (OSError, HTTPException, HTTPError, ValueError, KeyError, TypeError):
        return None
    return None


def _translate_fields_fallback(fields: dict[str, str], lang: SupportedLang) -> dict[str, str]:
    out: dict[str, str] = {}
    for k, v in fields.items():
        if not v.strip():
            out[k] = v
            continue
        translated = _translate_text_with_sarvam(v, lang)
        out[k] = translated if translated else v
    return out


def translate_catalogue_items(
    items: list[dict[str, Any]], lang: SupportedLang
) -> list[dict[str, Any]]:
    if lang == "en" or not items:
        return items

    missing_indices: list[int] = []
    results = [dict(item) for item in items]
    for i, item in enumerate(results):
        item["category"] = translate_category(str(item["category"]), lang)
        source_fields = {"name": str(item["name"]), "summary": str(item["summary"])}
        sha = _source_digest(source_fields)
        cached = _cache_get(f"card:{item['slug']}", sha, lang)
        if (
            cached
            and isinstance(cached.get("name"), str)
            and isinstance(cached.get("summary"), str)
            and _has_target_script(cached["name"], lang)
            and _has_target_script(cached["summary"], lang)
        ):
            item["name"] = cached["name"]
            item["summary"] = cached["summary"]
        else:
            missing_indices.append(i)

    if not missing_indices:
        return results

    chunk_size = 8
    chunks = [
        missing_indices[i : i + chunk_size]
        for i in range(0, len(missing_indices), chunk_size)
    ]

    def _process_chunk(chunk: list[int]) -> None:
        batch_payload = {
            "items": [
                {
                    "slug": str(items[idx]["slug"]),
                    "name": str(items[idx]["name"]),
                    "summary": str(items[idx]["summary"]),
                }
                for idx in chunk
            ]
        }
        translated = _translate_json_with_groq(batch_payload, lang)
        translated_items = translated.get("items") if isinstance(translated, dict) else None
        by_slug: dict[str, dict[str, str]] = {}
        if isinstance(translated_items, list):
            for row in translated_items:
                if (
                    isinstance(row, dict)
                    and isinstance(row.get("slug"), str)
                    and isinstance(row.get("name"), str)
                    and isinstance(row.get("summary"), str)
                    and _has_target_script(row["name"], lang)
                    and _has_target_script(row["summary"], lang)
                ):
                    by_slug[row["slug"]] = {
                        "name": row["name"].strip(),
                        "summary": row["summary"].strip(),
                    }

        for idx in chunk:
            orig = items[idx]
            slug = str(orig["slug"])
            source_fields = {"name": str(orig["name"]), "summary": str(orig["summary"])}
            sha = _source_digest(source_fields)
            entry = by_slug.get(slug)
            if entry is None:
                # Fallback to Sarvam if Groq was unavailable or skipped a slug
                fallback = _translate_fields_fallback(source_fields, lang)
                if (
                    fallback["name"] != source_fields["name"]
                    or fallback["summary"] != source_fields["summary"]
                ):
                    entry = fallback
            if entry is not None:
                results[idx]["name"] = entry["name"]
                results[idx]["summary"] = entry["summary"]
                _cache_set(f"card:{slug}", sha, lang, entry)

    if len(chunks) == 1:
        _process_chunk(chunks[0])
    else:
        with ThreadPoolExecutor(max_workers=min(3, len(chunks))) as pool:
            list(pool.map(_process_chunk, chunks))

    return results


def translate_catalogue_detail(record: dict[str, Any], lang: SupportedLang) -> dict[str, Any]:
    if lang == "en":
        return record
    out = dict(record)
    out["category"] = translate_category(str(out["category"]), lang)
    slug = str(out["slug"])
    source_fields = {
        "name": str(out.get("name", "")),
        "summary": str(out.get("summary", "")),
        "benefits": str(out.get("benefits", "")),
        "eligibility": str(out.get("eligibility", "")),
        "application": str(out.get("application", "")),
        "documents": str(out.get("documents", "")),
    }
    sha = _source_digest(source_fields)
    cached = _cache_get(f"detail:{slug}", sha, lang)
    if cached is not None and _has_target_script(str(cached.get("name", "")), lang):
        for field in source_fields:
            if isinstance(cached.get(field), str):
                out[field] = cached[field]
        return out

    translated = _translate_json_with_groq(source_fields, lang)
    cleaned: dict[str, str] | None = None
    if (
        isinstance(translated, dict)
        and all(isinstance(translated.get(field), str) for field in source_fields)
        and _has_target_script(str(translated.get("name", "")), lang)
        and _has_target_script(str(translated.get("summary", "")), lang)
    ):
        cleaned = {field: str(translated[field]).strip() for field in source_fields}
    else:
        fallback = _translate_fields_fallback(source_fields, lang)
        if any(fallback[f] != source_fields[f] for f in source_fields):
            cleaned = fallback

    if cleaned is not None:
        out.update(cleaned)
        _cache_set(f"detail:{slug}", sha, lang, cleaned)
        # Also warm card summary cache from detail translation
        card_fields = {"name": source_fields["name"], "summary": source_fields["summary"][:400]}
        _cache_set(
            f"card:{slug}",
            _source_digest(card_fields),
            lang,
            {"name": cleaned["name"], "summary": cleaned["summary"][:400]},
        )
    return out


def translate_assistant_payload(payload: dict[str, Any], lang: SupportedLang) -> dict[str, Any]:
    if lang == "en":
        return payload
    out = dict(payload)
    source_data = {
        "answer": str(out.get("answer", "")),
        "sources": [
            {"slug": str(s["slug"]), "name": str(s["name"]), "excerpt": str(s["excerpt"])}
            for s in out.get("sources", [])
        ],
    }
    sha = _source_digest(source_data)
    cached = _cache_get(f"assistant:{sha}", sha, lang)
    if cached is not None and isinstance(cached.get("answer"), str):
        out["answer"] = cached["answer"]
        if isinstance(cached.get("sources"), list):
            out["sources"] = cached["sources"]
        return out

    translated = _translate_json_with_groq(source_data, lang)
    if (
        isinstance(translated, dict)
        and isinstance(translated.get("answer"), str)
        and isinstance(translated.get("sources"), list)
        and len(translated["sources"]) == len(source_data["sources"])
    ):
        merged_sources = []
        for orig_s, trans_s in zip(out.get("sources", []), translated["sources"], strict=True):
            merged_sources.append(
                {
                    **orig_s,
                    "name": str(trans_s.get("name", orig_s["name"]))
                    if isinstance(trans_s, dict)
                    else orig_s["name"],
                    "excerpt": str(trans_s.get("excerpt", orig_s["excerpt"]))
                    if isinstance(trans_s, dict)
                    else orig_s["excerpt"],
                }
            )
        out["answer"] = translated["answer"].strip()
        out["sources"] = merged_sources
        _cache_set(
            f"assistant:{sha}",
            sha,
            lang,
            {"answer": out["answer"], "sources": merged_sources},
        )
    else:
        ans_t = _translate_text_with_sarvam(str(out.get("answer", "")), lang)
        if ans_t:
            out["answer"] = ans_t
        new_sources = []
        for s in out.get("sources", []):
            n_t = _translate_text_with_sarvam(str(s["name"]), lang) or s["name"]
            e_t = _translate_text_with_sarvam(str(s["excerpt"]), lang) or s["excerpt"]
            new_sources.append({**s, "name": n_t, "excerpt": e_t})
        out["sources"] = new_sources
    return out


def translate_match_results(results: list[Any], lang: SupportedLang) -> list[Any]:
    if lang == "en" or not results:
        return results

    payload = {
        "results": [
            {
                "id": str(r.scheme_id),
                "scheme_name": r.scheme_name,
                "benefit_text": r.benefit_text or "",
                "documents_text": r.documents_text or "",
                "application_text": r.application_text or "",
                "matching_reasons": list(r.matching_reasons),
            }
            for r in results
        ]
    }
    sha = _source_digest(payload)
    cached = _cache_get(f"matches:{sha}", sha, lang)
    translated_rows = cached.get("results") if cached else None
    if not isinstance(translated_rows, list):
        translated = _translate_json_with_groq(payload, lang)
        translated_rows = (
            translated.get("results")
            if isinstance(translated, dict) and isinstance(translated.get("results"), list)
            else None
        )
        if isinstance(translated_rows, list):
            _cache_set(f"matches:{sha}", sha, lang, {"results": translated_rows})

    if not isinstance(translated_rows, list):
        return results

    by_id = {
        str(row["id"]): row
        for row in translated_rows
        if isinstance(row, dict) and isinstance(row.get("id"), str)
    }
    updated: list[Any] = []
    for r in results:
        tr = by_id.get(str(r.scheme_id))
        if not tr:
            updated.append(r)
            continue
        reasons = tr.get("matching_reasons")
        updated.append(
            r.model_copy(
                update={
                    "scheme_name": str(tr.get("scheme_name") or r.scheme_name)[:255],
                    "benefit_text": (
                        str(tr["benefit_text"]) if tr.get("benefit_text") else r.benefit_text
                    ),
                    "documents_text": (
                        str(tr["documents_text"]) if tr.get("documents_text") else r.documents_text
                    ),
                    "application_text": (
                        str(tr["application_text"])
                        if tr.get("application_text")
                        else r.application_text
                    ),
                    "matching_reasons": (
                        [str(x) for x in reasons]
                        if isinstance(reasons, list) and all(isinstance(x, str) for x in reasons)
                        else r.matching_reasons
                    ),
                }
            )
        )
    return updated
