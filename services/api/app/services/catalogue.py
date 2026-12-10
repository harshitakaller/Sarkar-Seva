"""Read-only, provenance-labelled discovery over imported draft records."""

import re
import threading
import time
from collections import OrderedDict
from dataclasses import dataclass, field
from typing import Any
from weakref import WeakKeyDictionary

from sqlalchemy import Engine, Select, and_, case, false, func, literal, or_, select
from sqlalchemy.orm import Session

from app.core.config import get_settings
from app.core.scheme_links import extract_portal_urls, scheme_page_url
from app.db.enums import ReviewStatus
from app.db.kaggle_import import CSV_SHA256, DATASET_URL
from app.db.models import Scheme, SchemeVersion

NOTICE = (
    "These are unverified dataset records, not current official policy or an eligibility decision. "
    "Confirm requirements with the administering department before applying."
)
STOP_WORDS = {
    "the",
    "a",
    "an",
    "i",
    "am",
    "for",
    "of",
    "in",
    "to",
    "and",
    "is",
    "my",
    "me",
    "can",
    "what",
    "which",
    "how",
    "get",
    "need",
    "help",
    "with",
    "are",
    "financial",
    "please",
    "want",
    "scheme",
    "schemes",
    "do",
    "does",
    "you",
    "your",
    "know",
    "about",
    "offer",
    "offers",
    "there",
    "any",
    "tell",
    "could",
    "would",
    "should",
    "available",
    "benefits",
}
SYNONYMS = (
    {
        "scholarship",
        "scholarships",
        "student",
        "students",
        "college",
        "fees",
        "tuition",
        "education",
        "छात्रवृत्ति",
        "शिक्षा",
        "ವಿದ್ಯಾರ್ಥಿವೇತನ",
        "ಶಿಕ್ಷಣ",
    },
    {"farmer", "farmers", "farming", "agriculture", "agricultural", "किसान", "ರೈತ"},
    {"housing", "house", "home", "आवास", "ವಸತಿ"},
    {"pension", "elderly", "retirement", "पेंशन", "ಪಿಂಚಣಿ"},
    {"women", "woman", "female", "महिला", "ಮಹಿಳೆ"},
    {"disability", "disabled", "divyang", "दिव्यांग", "ವಿಕಲಚೇತನ"},
    {"health", "medical", "hospital", "treatment", "स्वास्थ्य", "चिकित्सा", "ಆರೋಗ್ಯ", "ವೈದ್ಯಕೀಯ"},
    {
        "business",
        "entrepreneur",
        "enterprise",
        "msme",
        "startup",
        "व्यवसाय",
        "उद्यम",
        "ವ್ಯಾಪಾರ",
        "ಉದ್ಯಮ",
    },
    {"employment", "job", "skill", "training", "रोजगार", "कौशल", "ಉದ್ಯೋಗ", "ಕೌಶಲ್ಯ"},
    {"loan", "loans", "credit", "subsidy", "ऋण", "सब्सिडी", "ಸಾಲ", "ಸಬ್ಸಿಡಿ"},
)
_SYNONYM_LOOKUP: dict[str, tuple[str, ...]] = {
    word: tuple(sorted(group)) for group in SYNONYMS for word in group
}
_TOKEN_RE = re.compile(r"[^\W_][\w\u0900-\u097f\u0c80-\u0cff]*")
_PRODUCTION_FINGERPRINT_TTL_S = 30.0
_SEARCH_CACHE_MAX = 256
_ASSISTANT_CACHE_MAX = 128


@dataclass(frozen=True, slots=True)
class _CatalogueEntry:
    slug: str
    name: str
    name_cf: str
    category: str
    government_level: str
    summary_short: str
    summary_full: str
    summary_cf: str
    benefits: str
    eligibility: str
    application: str
    documents: str
    dataset_url: str
    scheme_url: str
    portal_urls: tuple[str, ...]
    raw_categories: frozenset[str]

    def to_summary(self) -> dict[str, Any]:
        return {
            "slug": self.slug,
            "name": self.name,
            "category": self.category,
            "government_level": self.government_level,
            "summary": self.summary_short,
            "verification_status": "unverified",
            "scheme_url": self.scheme_url,
            "portal_urls": list(self.portal_urls),
        }

    def to_detail(self) -> dict[str, Any]:
        return {
            **self.to_summary(),
            "summary": self.summary_full,
            "benefits": self.benefits,
            "eligibility": self.eligibility,
            "application": self.application,
            "documents": self.documents,
            "official_url": None,
            "dataset_url": self.dataset_url,
            "notice": NOTICE,
        }


@dataclass(slots=True)
class _CatalogueSnapshot:
    fingerprint: tuple[int, Any, Any]
    checked_at: float
    entries: tuple[_CatalogueEntry, ...]
    by_slug: dict[str, _CatalogueEntry]
    categories: list[str]
    by_category: dict[str, tuple[int, ...]]
    by_level: dict[str, tuple[int, ...]]
    search_cache: OrderedDict[tuple[str, str, str], tuple[int, ...]] = field(
        default_factory=OrderedDict
    )
    assistant_cache: OrderedDict[str, list[dict[str, Any]]] = field(default_factory=OrderedDict)
    cache_lock: threading.Lock = field(default_factory=threading.Lock)


@dataclass(slots=True)
class _EngineCacheSlot:
    lock: threading.RLock = field(default_factory=threading.RLock)
    snapshot: _CatalogueSnapshot | None = None


_CACHE_GUARD = threading.Lock()
_ENGINE_CACHES: WeakKeyDictionary[Engine, _EngineCacheSlot] = WeakKeyDictionary()


def _extract_tokens(text: str) -> list[str]:
    return sorted(
        {
            t.casefold()
            for t in _TOKEN_RE.findall(text)
            if t.casefold() not in STOP_WORDS
        }
    )[:24]


def _is_valid_import(raw: Any) -> bool:
    return (
        isinstance(raw, dict)
        and raw.get("schema_version") == "candidate-import-v1"
        and raw.get("source_dataset") == DATASET_URL
        and raw.get("source_sha256") == CSV_SHA256
        and raw.get("unverified") is True
    )


def _fetch_fingerprint(session: Session) -> tuple[int, Any, Any]:
    row = session.execute(
        select(
            func.count(SchemeVersion.id),
            func.max(SchemeVersion.created_at),
            func.max(Scheme.updated_at),
        )
        .select_from(SchemeVersion)
        .join(Scheme, Scheme.id == SchemeVersion.scheme_id)
        .where(
            SchemeVersion.review_status == ReviewStatus.DRAFT,
            SchemeVersion.published_at.is_(None),
            SchemeVersion.verified_at.is_(None),
        )
    ).one()
    return (int(row[0] or 0), row[1], row[2])


def _build_snapshot(session: Session, fingerprint: tuple[int, Any, Any]) -> _CatalogueSnapshot:
    rows = session.execute(
        select(Scheme, SchemeVersion)
        .join(SchemeVersion, SchemeVersion.scheme_id == Scheme.id)
        .where(
            SchemeVersion.review_status == ReviewStatus.DRAFT,
            SchemeVersion.published_at.is_(None),
            SchemeVersion.verified_at.is_(None),
        )
        .order_by(Scheme.name, Scheme.id)
    ).all()

    entries: list[_CatalogueEntry] = []
    all_categories: set[str] = set()
    category_buckets: dict[str, list[int]] = {}
    level_buckets: dict[str, list[int]] = {"central": [], "state": []}

    for scheme, version in rows:
        raw: dict[str, Any] = version.eligibility_json
        if not _is_valid_import(raw):
            continue
        raw_labels = raw.get("raw_categories")
        labels = frozenset(
            label
            for label in (raw_labels if isinstance(raw_labels, list) else [])
            if isinstance(label, str)
        )
        all_categories.update(labels)
        idx = len(entries)
        level_value = scheme.government_level.value
        entry = _CatalogueEntry(
            slug=scheme.slug,
            name=scheme.name,
            name_cf=scheme.name.casefold(),
            category=scheme.category,
            government_level=level_value,
            summary_short=version.summary[:400],
            summary_full=version.summary,
            summary_cf=version.summary.casefold(),
            benefits=version.benefit_text,
            eligibility=str(raw.get("raw_eligibility_text", "")),
            application=str(raw.get("raw_application_text", "")),
            documents=str(raw.get("raw_documents_text", "")),
            dataset_url=str(raw.get("source_dataset", "")),
            scheme_url=scheme_page_url(scheme.slug, raw),
            portal_urls=tuple(
                extract_portal_urls(
                    str(raw.get("raw_application_text", "")),
                    version.summary,
                    version.benefit_text,
                    str(raw.get("raw_eligibility_text", "")),
                    str(raw.get("raw_documents_text", "")),
                )
            ),
            raw_categories=labels,
        )
        entries.append(entry)
        for label in labels:
            category_buckets.setdefault(label, []).append(idx)
        level_buckets.setdefault(level_value, []).append(idx)

    return _CatalogueSnapshot(
        fingerprint=fingerprint,
        checked_at=time.monotonic(),
        entries=tuple(entries),
        by_slug={entry.slug: entry for entry in entries},
        categories=sorted(all_categories),
        by_category={k: tuple(v) for k, v in category_buckets.items()},
        by_level={k: tuple(v) for k, v in level_buckets.items()},
    )


def _get_snapshot(
    session: Session, *, verify_db: bool = False
) -> _CatalogueSnapshot | None:
    bind = session.get_bind()
    if not isinstance(bind, Engine):
        return None
    if session.new or session.dirty or session.deleted:
        return None

    with _CACHE_GUARD:
        slot = _ENGINE_CACHES.get(bind)
        if slot is None:
            slot = _EngineCacheSlot()
            _ENGINE_CACHES[bind] = slot

    is_prod = get_settings().app_env == "production"
    now = time.monotonic()
    snap = slot.snapshot
    if (
        snap is not None
        and not verify_db
        and is_prod
        and (now - snap.checked_at) < _PRODUCTION_FINGERPRINT_TTL_S
    ):
        return snap

    with slot.lock:
        snap = slot.snapshot
        now = time.monotonic()
        if (
            snap is not None
            and not verify_db
            and is_prod
            and (now - snap.checked_at) < _PRODUCTION_FINGERPRINT_TTL_S
        ):
            return snap
        fingerprint = _fetch_fingerprint(session)
        if snap is not None and snap.fingerprint == fingerprint:
            snap.checked_at = now
            return snap
        snap = _build_snapshot(session, fingerprint)
        slot.snapshot = snap
        return snap


def warm_catalogue_cache(session: Session) -> int:
    """Preload the in-memory catalogue index at startup."""
    snapshot = _get_snapshot(session, verify_db=True)
    if snapshot is not None:
        return len(snapshot.entries)
    return session.scalar(select(func.count()).select_from(draft_query().subquery())) or 0


def catalogue_count(session: Session) -> int:
    """Return the count of valid imported catalogue records while verifying DB connectivity."""
    snapshot = _get_snapshot(session, verify_db=True)
    if snapshot is not None:
        return len(snapshot.entries)
    return session.scalar(select(func.count()).select_from(draft_query().subquery())) or 0


def search_expression(q: str, *, require_all: bool = False) -> tuple[Any, Any]:
    """Portable weighted keyword retrieval, without models or generated policy."""
    tokens = _extract_tokens(q)
    conditions = []
    scores = []
    for token in tokens:
        aliases = _SYNONYM_LOOKUP.get(token, (token,))
        # Tokens contain only Unicode word characters: no SQL wildcard expansion.
        title = or_(*(Scheme.name.ilike(f"%{word}%") for word in aliases))
        body = or_(*(SchemeVersion.summary.ilike(f"%{word}%") for word in aliases))
        exact_title = Scheme.name.ilike(f"%{token}%")
        conditions.append(or_(title, body))
        scores.append(case((exact_title, 8), (title, 4), (body, 1), else_=0))
    predicate = (and_(*conditions) if require_all else or_(*conditions)) if conditions else false()
    return predicate, sum(scores, literal(0))


def draft_query() -> Select[Scheme, SchemeVersion]:
    return (
        select(Scheme, SchemeVersion)
        .join(SchemeVersion, SchemeVersion.scheme_id == Scheme.id)
        .where(
            SchemeVersion.review_status == ReviewStatus.DRAFT,
            SchemeVersion.published_at.is_(None),
            SchemeVersion.verified_at.is_(None),
            SchemeVersion.eligibility_json["schema_version"].as_string() == "candidate-import-v1",
            SchemeVersion.eligibility_json["source_dataset"].as_string() == DATASET_URL,
            SchemeVersion.eligibility_json["source_sha256"].as_string() == CSV_SHA256,
            SchemeVersion.eligibility_json["unverified"].as_boolean().is_(True),
        )
    )


def summary(scheme: Scheme, version: SchemeVersion) -> dict[str, Any]:
    raw: dict[str, Any] = version.eligibility_json
    return {
        "slug": scheme.slug,
        "name": scheme.name,
        "category": scheme.category,
        "government_level": scheme.government_level.value,
        "summary": version.summary[:400],
        "verification_status": "unverified",
        "scheme_url": scheme_page_url(scheme.slug, raw),
        "portal_urls": extract_portal_urls(
            str(raw.get("raw_application_text", "")),
            version.summary,
            version.benefit_text,
            str(raw.get("raw_eligibility_text", "")),
            str(raw.get("raw_documents_text", "")),
        ),
    }


def _rank_snapshot_indices(
    snapshot: _CatalogueSnapshot, q: str, category: str, level: str
) -> tuple[int, ...]:
    q_stripped = q.strip()
    tokens = _extract_tokens(q_stripped) if q_stripped else []
    cache_key = (" ".join(tokens) if q_stripped else "", category, level)
    if q_stripped and not tokens:
        return ()

    with snapshot.cache_lock:
        cached = snapshot.search_cache.get(cache_key)
        if cached is not None:
            snapshot.search_cache.move_to_end(cache_key)
            return cached

    candidate_indices: Any
    if category:
        cat_indices = snapshot.by_category.get(category)
        if not cat_indices:
            return ()
        if level:
            entries = snapshot.entries
            candidate_indices = [i for i in cat_indices if entries[i].government_level == level]
        else:
            candidate_indices = cat_indices
    elif level:
        candidate_indices = snapshot.by_level.get(level, ())
    else:
        candidate_indices = range(len(snapshot.entries))

    if not tokens:
        result = tuple(candidate_indices)
    else:
        entries = snapshot.entries
        token_aliases = [(token, _SYNONYM_LOOKUP.get(token, (token,))) for token in tokens]
        scored: list[tuple[int, int]] = []
        for idx in candidate_indices:
            entry = entries[idx]
            name_cf = entry.name_cf
            summary_cf = entry.summary_cf
            total_score = 0
            for token, aliases in token_aliases:
                if token in name_cf:
                    total_score += 8
                elif any(alias in name_cf for alias in aliases):
                    total_score += 4
                elif any(alias in summary_cf for alias in aliases):
                    total_score += 1
            if total_score > 0:
                scored.append((-total_score, idx))
        scored.sort()
        result = tuple(idx for _, idx in scored)

    with snapshot.cache_lock:
        snapshot.search_cache[cache_key] = result
        snapshot.search_cache.move_to_end(cache_key)
        if len(snapshot.search_cache) > _SEARCH_CACHE_MAX:
            snapshot.search_cache.popitem(last=False)
    return result


def list_catalogue(
    session: Session, q: str, category: str, level: str, offset: int, limit: int
) -> dict[str, Any]:
    snapshot = _get_snapshot(session)
    if snapshot is not None:
        matched = _rank_snapshot_indices(snapshot, q, category, level)
        entries = snapshot.entries
        page = matched[offset : offset + limit]
        return {
            "items": [entries[i].to_summary() for i in page],
            "total": len(matched),
            "offset": offset,
            "limit": limit,
            "categories": snapshot.categories,
            "notice": NOTICE,
        }

    statement = draft_query()
    category_rows = session.execute(
        draft_query().with_only_columns(
            SchemeVersion.id,
            SchemeVersion.eligibility_json["raw_categories"],
            maintain_column_froms=True,
        )
    ).all()
    categories = sorted(
        {
            label
            for _, labels in category_rows
            if isinstance(labels, list)
            for label in labels
            if isinstance(label, str)
        }
    )
    score = None
    if q.strip():
        condition, score = search_expression(q)
        statement = statement.where(condition)
    if category:
        matching_ids = [
            version_id
            for version_id, labels in category_rows
            if isinstance(labels, list) and category in labels
        ]
        statement = statement.where(SchemeVersion.id.in_(matching_ids))
    if level:
        statement = statement.where(Scheme.government_level == level)
    total = session.scalar(select(func.count()).select_from(statement.subquery())) or 0
    order = (
        [score.desc(), Scheme.name, Scheme.id] if score is not None else [Scheme.name, Scheme.id]
    )
    rows = session.execute(statement.order_by(*order).offset(offset).limit(limit))
    return {
        "items": [summary(s, v) for s, v in rows],
        "total": total,
        "offset": offset,
        "limit": limit,
        "categories": categories,
        "notice": NOTICE,
    }


def catalogue_detail(session: Session, slug: str) -> dict[str, Any] | None:
    snapshot = _get_snapshot(session)
    if snapshot is not None:
        entry = snapshot.by_slug.get(slug)
        return entry.to_detail() if entry is not None else None

    row = session.execute(draft_query().where(Scheme.slug == slug)).first()
    if row is None:
        return None
    scheme, version = row
    raw = version.eligibility_json
    return {
        **summary(scheme, version),
        "summary": version.summary,
        "benefits": version.benefit_text,
        "eligibility": raw.get("raw_eligibility_text", ""),
        "application": raw.get("raw_application_text", ""),
        "documents": raw.get("raw_documents_text", ""),
        "official_url": None,
        "dataset_url": raw.get("source_dataset", ""),
        "notice": NOTICE,
    }


def relevant_excerpt(text: str, question: str) -> str:
    if len(text) <= 1200:
        return text
    terms = {
        token.casefold()
        for token in _TOKEN_RE.findall(question)
        if token.casefold() not in STOP_WORDS
    }
    aliases = {
        alias
        for term in terms
        for alias in _SYNONYM_LOOKUP.get(term, (term,))
    }
    lowered = text.casefold()
    positions = [lowered.find(term) for term in aliases if term in lowered]
    start = max(0, min(positions, default=0) - 120)
    excerpt = text[start : start + 1196]
    return ("… " if start else "") + excerpt + (" …" if start + 1196 < len(text) else "")


def _retrieve_sources_from_snapshot(
    snapshot: _CatalogueSnapshot, question: str
) -> list[dict[str, Any]]:
    tokens = _extract_tokens(question)
    if not tokens:
        return []
    cache_key = " ".join(tokens)
    with snapshot.cache_lock:
        cached = snapshot.assistant_cache.get(cache_key)
        if cached is not None:
            snapshot.assistant_cache.move_to_end(cache_key)
            return cached

    token_aliases = [(token, _SYNONYM_LOOKUP.get(token, (token,))) for token in tokens]
    scored: list[tuple[int, int]] = []
    for idx, entry in enumerate(snapshot.entries):
        name_cf = entry.name_cf
        summary_cf = entry.summary_cf
        total_score = 0
        matched_all = True
        for token, aliases in token_aliases:
            if token in name_cf:
                total_score += 8
            elif any(alias in name_cf for alias in aliases):
                total_score += 4
            elif any(alias in summary_cf for alias in aliases):
                total_score += 1
            else:
                matched_all = False
                break
        if matched_all:
            scored.append((-total_score, idx))
    scored.sort()
    sources = [
        {
            "slug": snapshot.entries[idx].slug,
            "name": snapshot.entries[idx].name,
            "excerpt": relevant_excerpt(snapshot.entries[idx].summary_full, question),
            "verification_status": "unverified",
            "scheme_url": snapshot.entries[idx].scheme_url,
            "portal_urls": list(snapshot.entries[idx].portal_urls),
        }
        for _, idx in scored[:5]
    ]
    with snapshot.cache_lock:
        snapshot.assistant_cache[cache_key] = sources
        snapshot.assistant_cache.move_to_end(cache_key)
        if len(snapshot.assistant_cache) > _ASSISTANT_CACHE_MAX:
            snapshot.assistant_cache.popitem(last=False)
    return sources


def retrieve_answer(session: Session, question: str) -> dict[str, Any]:
    snapshot = _get_snapshot(session)
    if snapshot is not None:
        sources = _retrieve_sources_from_snapshot(snapshot, question)
    else:
        condition, score = search_expression(question, require_all=True)
        rows = session.execute(
            draft_query()
            .where(condition)
            .order_by(
                score.desc() if hasattr(score, "desc") else Scheme.name,
                Scheme.name,
                Scheme.id,
            )
            .limit(5)
        )
        sources = [
            {
                "slug": s.slug,
                "name": s.name,
                "excerpt": relevant_excerpt(v.summary, question),
                "verification_status": "unverified",
                "scheme_url": scheme_page_url(s.slug, v.eligibility_json),
                "portal_urls": extract_portal_urls(
                    str(v.eligibility_json.get("raw_application_text", "")),
                    v.summary,
                    v.benefit_text,
                    str(v.eligibility_json.get("raw_eligibility_text", "")),
                    str(v.eligibility_json.get("raw_documents_text", "")),
                ),
            }
            for s, v in rows
        ]
    return {
        "mode": "extractive",
        "answer": (
            "I found these relevant passages in the imported scheme records. Open each record "
            "to read its benefits, requirements and application guidance."
            if sources
            else "I could not find supporting scheme records. Try a scheme name or a "
            "specific need, such as scholarship, housing or farming."
        ),
        "sources": sources,
        "notice": NOTICE,
    }
