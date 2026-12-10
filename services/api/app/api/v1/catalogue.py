"""Public reference catalogue, separate from verified publication and curation."""

from typing import Annotated, Literal

from fastapi import APIRouter, Depends, HTTPException, Query, Response
from pydantic import BaseModel, Field, field_validator
from sqlalchemy.orm import Session

from app.api.dependencies import get_db_session
from app.services.catalogue import catalogue_detail, list_catalogue, retrieve_answer
from app.services.scheme_translation import (
    SupportedLang,
    translate_assistant_payload,
    translate_catalogue_detail,
    translate_catalogue_items,
)

router = APIRouter(prefix="/api/v1", tags=["catalogue"])
Database = Annotated[Session, Depends(get_db_session)]
_READ_CACHE_HEADER = "public, max-age=60, stale-while-revalidate=300"


class AskRequest(BaseModel):
    question: str = Field(min_length=2, max_length=2000)
    lang: SupportedLang = "en"

    @field_validator("question")
    @classmethod
    def nonblank(cls, value: str) -> str:
        if len(value.strip()) < 2:
            raise ValueError("Enter a question of at least two characters")
        return value.strip()


@router.get("/catalogue")
def catalogue(
    response: Response,
    session: Database,
    q: Annotated[str, Query(max_length=200)] = "",
    category: Annotated[str, Query(max_length=100)] = "",
    level: Literal["", "central", "state"] = "",
    offset: Annotated[int, Query(ge=0, le=100000)] = 0,
    limit: Annotated[int, Query(ge=1, le=60)] = 24,
    lang: SupportedLang = "en",
) -> dict[str, object]:
    response.headers["Cache-Control"] = _READ_CACHE_HEADER
    payload = list_catalogue(session, q, category, level, offset, limit)
    if lang != "en":
        payload["items"] = translate_catalogue_items(list(payload["items"]), lang)
    return payload


@router.get("/catalogue/{slug}")
def detail(
    slug: str,
    response: Response,
    session: Database,
    lang: SupportedLang = "en",
) -> dict[str, object]:
    result = catalogue_detail(session, slug)
    if result is None:
        raise HTTPException(status_code=404, detail="Scheme record not found.")
    response.headers["Cache-Control"] = _READ_CACHE_HEADER
    if lang != "en":
        return translate_catalogue_detail(result, lang)
    return result


@router.post("/assistant")
def assistant(payload: AskRequest, session: Database) -> dict[str, object]:
    result = retrieve_answer(session, payload.question)
    if payload.lang != "en":
        return translate_assistant_payload(result, payload.lang)
    return result
