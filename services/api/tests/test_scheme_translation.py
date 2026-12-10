"""Multilingual scheme translation and caching tests."""

from app.services import scheme_translation


def test_category_translations_cover_all_catalogue_categories() -> None:
    assert scheme_translation.translate_category("Education & Learning", "en") == (
        "Education & Learning"
    )
    assert scheme_translation.translate_category("Education & Learning", "hi") != (
        "Education & Learning"
    )
    assert scheme_translation.translate_category("Education & Learning", "kn") != (
        "Education & Learning"
    )


def test_catalogue_items_translate_with_groq_and_cache(monkeypatch, tmp_path) -> None:
    scheme_translation._MEM_CACHE.clear()
    monkeypatch.setattr(scheme_translation, "_CACHE_DB_PATH", tmp_path / "translations.sqlite3")
    calls = 0

    def fake_groq(payload, lang):
        nonlocal calls
        calls += 1
        assert lang == "hi"
        return {
            "items": [
                {
                    "slug": item["slug"],
                    "name": "छात्रवृत्ति योजना",
                    "summary": "छात्रों के लिए वित्तीय सहायता।",
                }
                for item in payload["items"]
            ]
        }

    monkeypatch.setattr(scheme_translation, "_translate_json_with_groq", fake_groq)
    items = [
        {
            "slug": "student-aid",
            "name": "Student Aid",
            "category": "Education & Learning",
            "government_level": "central",
            "summary": "Tuition support for students.",
            "verification_status": "unverified",
        }
    ]
    first = scheme_translation.translate_catalogue_items(items, "hi")
    second = scheme_translation.translate_catalogue_items(items, "hi")
    assert first[0]["name"] == "छात्रवृत्ति योजना"
    assert first[0]["category"] == "शिक्षा और अध्ययन"
    assert second[0]["name"] == "छात्रवृत्ति योजना"
    assert calls == 1


def test_detail_translation_falls_back_gracefully_when_unconfigured(
    monkeypatch, tmp_path
) -> None:
    scheme_translation._MEM_CACHE.clear()
    monkeypatch.setattr(scheme_translation, "_CACHE_DB_PATH", tmp_path / "translations.sqlite3")
    monkeypatch.setattr(scheme_translation, "_translate_json_with_groq", lambda *_: None)
    monkeypatch.setattr(scheme_translation, "_translate_text_with_sarvam", lambda *_: None)
    record = {
        "slug": "sample",
        "name": "Sample Scheme",
        "category": "Housing & Shelter",
        "government_level": "state",
        "summary": "Housing aid.",
        "benefits": "Grant of ₹50,000.",
        "eligibility": "Resident only.",
        "application": "Step 1: Apply.",
        "documents": "ID Proof.",
        "official_url": None,
        "dataset_url": "https://example.invalid",
        "notice": "Notice",
        "verification_status": "unverified",
    }
    translated = scheme_translation.translate_catalogue_detail(record, "kn")
    assert translated["category"] == "ವಸತಿ ಮತ್ತು ಆಶ್ರಯ"
    assert translated["name"] == "Sample Scheme"
