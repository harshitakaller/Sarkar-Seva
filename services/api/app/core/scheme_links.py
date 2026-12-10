"""Helpers for deriving direct scheme pages and extracting official portal URLs."""

from __future__ import annotations

import ipaddress
import re
from typing import Any
from urllib.parse import urlparse

_URL_RE = re.compile(r"https?://[^\s<>\"'\]\[`]+", re.IGNORECASE)
_MYSCHEME_SCHEME_BASE = "https://www.myscheme.gov.in/schemes"
_BLOCKED_HOSTS = {
    "kaggle.com",
    "www.kaggle.com",
    "localhost",
    "127.0.0.1",
    "0.0.0.0",
    "example.com",
    "example.net",
    "example.org",
}


def scheme_page_url(slug: str, raw: dict[str, Any] | None = None) -> str:
    """Return the canonical myScheme page URL for an imported scheme slug."""

    raw_slug = raw.get("source_slug") if isinstance(raw, dict) else None
    clean_slug = (raw_slug if isinstance(raw_slug, str) and raw_slug.strip() else slug).strip()
    return f"{_MYSCHEME_SCHEME_BASE}/{clean_slug}"


def _clean_candidate_url(raw_match: str) -> str | None:
    candidate = raw_match.strip().rstrip(".,;:!?\"'`_")
    while candidate.endswith(")") and candidate.count(")") > candidate.count("("):
        candidate = candidate[:-1].rstrip(".,;:!?\"'`_")
    if not candidate:
        return None
    lower = candidate.lower()
    if lower.startswith("https://"):
        candidate = "https://" + candidate[8:]
    elif lower.startswith("http://"):
        candidate = "http://" + candidate[7:]
    else:
        return None

    parsed = urlparse(candidate)
    host = (parsed.hostname or "").lower().rstrip(".")
    if not host or "." not in host or host in _BLOCKED_HOSTS:
        return None
    if host.endswith((".example", ".invalid", ".localhost", ".test")):
        return None
    try:
        ipaddress.ip_address(host)
        return None
    except ValueError:
        pass
    return parsed.geturl()


def extract_portal_urls(*texts: str | None) -> list[str]:
    """Extract clean, deduplicated application/portal URLs from scheme text."""

    seen_keys: set[str] = set()
    urls: list[str] = []
    for text in texts:
        if not text:
            continue
        for match in _URL_RE.findall(text):
            cleaned = _clean_candidate_url(match)
            if not cleaned:
                continue
            parsed = urlparse(cleaned)
            host = (parsed.hostname or "").lower()
            path = parsed.path.rstrip("/")
            if host in {"myscheme.gov.in", "www.myscheme.gov.in"} and (
                path == "/search" or path.startswith("/schemes/")
            ):
                continue
            dedupe_key = f"{host}{path.lower()}?{parsed.query}"
            if dedupe_key in seen_keys:
                continue
            seen_keys.add(dedupe_key)
            urls.append(cleaned)
    return urls
