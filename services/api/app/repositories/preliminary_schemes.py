"""Direct SQL access to imported, unverified scheme records."""

import json
import threading
import time
from dataclasses import dataclass, field
from typing import Any
from uuid import UUID
from weakref import WeakKeyDictionary

from sqlalchemy import Engine, String, cast, func, or_, select
from sqlalchemy.orm import Session

from app.core.config import get_settings
from app.db.enums import GovernmentLevel, ReviewStatus
from app.db.models import Scheme, SchemeVersion

_PRODUCTION_FINGERPRINT_TTL_S = 30.0


@dataclass(frozen=True)
class PreliminaryScheme:
    scheme_id: UUID
    scheme_version_id: UUID
    slug: str
    name: str
    government_level: GovernmentLevel
    state_code: str | None
    category: str
    summary: str
    benefit_text: str
    eligibility_text: str
    application_text: str
    documents_text: str
    categories: tuple[str, ...]
    tags: tuple[str, ...]


@dataclass(frozen=True, slots=True)
class _IndexedPreliminary:
    scheme: PreliminaryScheme
    searchable_blob: str


@dataclass(slots=True)
class _PreliminarySnapshot:
    fingerprint: tuple[int, Any, Any]
    checked_at: float
    items: tuple[_IndexedPreliminary, ...]


@dataclass(slots=True)
class _PreliminaryCacheSlot:
    lock: threading.RLock = field(default_factory=threading.RLock)
    snapshot: _PreliminarySnapshot | None = None


_CACHE_GUARD = threading.Lock()
_ENGINE_CACHES: WeakKeyDictionary[Engine, _PreliminaryCacheSlot] = WeakKeyDictionary()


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


def _to_preliminary_scheme(
    scheme: Scheme, version: SchemeVersion, raw: dict[str, Any]
) -> PreliminaryScheme:
    return PreliminaryScheme(
        scheme_id=scheme.id,
        scheme_version_id=version.id,
        slug=scheme.slug,
        name=scheme.name,
        government_level=scheme.government_level,
        state_code=scheme.state_code,
        category=scheme.category,
        summary=version.summary,
        benefit_text=version.benefit_text,
        eligibility_text=str(raw.get("raw_eligibility_text", "")),
        application_text=str(raw.get("raw_application_text", "")),
        documents_text=str(raw.get("raw_documents_text", "")),
        categories=tuple(str(value) for value in raw.get("raw_categories", [])),
        tags=tuple(str(value) for value in raw.get("raw_tags", [])),
    )


def _build_snapshot(session: Session, fingerprint: tuple[int, Any, Any]) -> _PreliminarySnapshot:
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
    indexed: list[_IndexedPreliminary] = []
    for scheme, version in rows:
        raw: dict[str, Any] = version.eligibility_json
        if raw.get("schema_version") != "candidate-import-v1" or not raw.get("unverified"):
            continue
        item = _to_preliminary_scheme(scheme, version, raw)
        blob = "\n".join(
            (
                scheme.name.casefold(),
                scheme.category.casefold(),
                version.summary.casefold(),
                version.benefit_text.casefold(),
                json.dumps(raw, ensure_ascii=False).casefold(),
            )
        )
        indexed.append(_IndexedPreliminary(scheme=item, searchable_blob=blob))
    return _PreliminarySnapshot(
        fingerprint=fingerprint,
        checked_at=time.monotonic(),
        items=tuple(indexed),
    )


def _get_snapshot(session: Session) -> _PreliminarySnapshot | None:
    bind = session.get_bind()
    if not isinstance(bind, Engine):
        return None
    if session.new or session.dirty or session.deleted:
        return None

    with _CACHE_GUARD:
        slot = _ENGINE_CACHES.get(bind)
        if slot is None:
            slot = _PreliminaryCacheSlot()
            _ENGINE_CACHES[bind] = slot

    is_prod = get_settings().app_env == "production"
    now = time.monotonic()
    snap = slot.snapshot
    if snap is not None and is_prod and (now - snap.checked_at) < _PRODUCTION_FINGERPRINT_TTL_S:
        return snap

    with slot.lock:
        snap = slot.snapshot
        now = time.monotonic()
        if snap is not None and is_prod and (now - snap.checked_at) < _PRODUCTION_FINGERPRINT_TTL_S:
            return snap
        fingerprint = _fetch_fingerprint(session)
        if snap is not None and snap.fingerprint == fingerprint:
            snap.checked_at = now
            return snap
        snap = _build_snapshot(session, fingerprint)
        slot.snapshot = snap
        return snap


class PreliminarySchemeRepository:
    """Read candidate-import records without embeddings or semantic search."""

    def __init__(self, session: Session) -> None:
        self.session = session

    def list_candidates(
        self, *, search_terms: set[str] | None = None, limit: int = 5000
    ) -> list[PreliminaryScheme]:
        if not 1 <= limit <= 5000:
            raise ValueError("limit must be between 1 and 5000")
        terms = sorted(
            {term.strip().casefold() for term in (search_terms or set()) if len(term.strip()) >= 2}
        )
        snapshot = _get_snapshot(self.session)
        if snapshot is not None:
            if not terms:
                return [item.scheme for item in snapshot.items[:limit]]
            results: list[PreliminaryScheme] = []
            for item in snapshot.items:
                blob = item.searchable_blob
                if any(term in blob for term in terms):
                    results.append(item.scheme)
                    if len(results) >= limit:
                        break
            return results

        eligibility_text = cast(SchemeVersion.eligibility_json, String)
        statement = (
            select(Scheme, SchemeVersion)
            .join(SchemeVersion, SchemeVersion.scheme_id == Scheme.id)
            .where(
                SchemeVersion.review_status == ReviewStatus.DRAFT,
                SchemeVersion.published_at.is_(None),
                SchemeVersion.verified_at.is_(None),
                eligibility_text.contains("candidate-import-v1"),
            )
            .order_by(Scheme.name, Scheme.id)
        )
        if terms:
            searchable = (
                Scheme.name,
                Scheme.category,
                SchemeVersion.summary,
                SchemeVersion.benefit_text,
                eligibility_text,
            )
            statement = statement.where(
                or_(
                    *(
                        cast(column, String).ilike(f"%{_escape_like(term)}%", escape="\\")
                        for term in terms
                        for column in searchable
                    )
                )
            )
        rows = self.session.execute(statement.limit(limit)).all()
        candidates: list[PreliminaryScheme] = []
        for scheme, version in rows:
            raw: dict[str, Any] = version.eligibility_json
            if raw.get("schema_version") != "candidate-import-v1" or not raw.get("unverified"):
                continue
            candidates.append(_to_preliminary_scheme(scheme, version, raw))
        return candidates


def warm_preliminary_cache(session: Session) -> int:
    """Preload the in-memory preliminary scheme index at startup."""
    snapshot = _get_snapshot(session)
    return len(snapshot.items) if snapshot is not None else 0


def _escape_like(value: str) -> str:
    return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
