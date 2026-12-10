"""Database-backed sign-up, sign-in, and persistent profile routes."""

from typing import Annotated

from fastapi import APIRouter, Depends, Header, HTTPException, Response, status
from sqlalchemy.orm import Session

from app.api.dependencies import get_db_session
from app.schemas.auth import (
    AccountUserResponse,
    AuthTokenResponse,
    SaveAccountProfileRequest,
    SignInRequest,
    SignUpRequest,
)
from app.services.auth import (
    AccountAlreadyExistsError,
    InvalidAuthSessionError,
    InvalidCredentialsError,
    authenticate_account,
    clear_account_profile,
    get_account_response,
    register_account,
    require_authenticated_account,
    save_account_profile,
    sign_out_token,
)

router = APIRouter(prefix="/api/v1/auth", tags=["auth"])
Database = Annotated[Session, Depends(get_db_session)]


def _bearer_token(authorization: str | None) -> str:
    if not authorization:
        return ""
    scheme, _, token = authorization.partition(" ")
    if scheme.lower() != "bearer":
        return ""
    return token.strip()


@router.post("/signup", response_model=AuthTokenResponse, status_code=status.HTTP_201_CREATED)
def signup(payload: SignUpRequest, session: Database) -> AuthTokenResponse:
    try:
        token, user = register_account(
            session, name=payload.name, email=payload.email, password=payload.password
        )
    except AccountAlreadyExistsError as exc:
        raise HTTPException(
            status_code=status.HTTP_409_CONFLICT,
            detail=str(exc),
        ) from exc
    session.commit()
    return AuthTokenResponse(access_token=token, user=user)


@router.post("/signin", response_model=AuthTokenResponse)
def signin(payload: SignInRequest, session: Database) -> AuthTokenResponse:
    try:
        token, user = authenticate_account(
            session, email=payload.email, password=payload.password
        )
    except InvalidCredentialsError as exc:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail=str(exc),
        ) from exc
    session.commit()
    return AuthTokenResponse(access_token=token, user=user)


@router.post("/signout", status_code=status.HTTP_204_NO_CONTENT)
def signout(
    session: Database,
    authorization: Annotated[str | None, Header()] = None,
) -> Response:
    sign_out_token(session, _bearer_token(authorization))
    session.commit()
    return Response(status_code=status.HTTP_204_NO_CONTENT)


@router.get("/me", response_model=AccountUserResponse)
def current_user(
    session: Database,
    authorization: Annotated[str | None, Header()] = None,
) -> AccountUserResponse:
    try:
        account = require_authenticated_account(session, _bearer_token(authorization))
    except InvalidAuthSessionError as exc:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail=str(exc)) from exc
    return get_account_response(account)


@router.put("/profile", response_model=AccountUserResponse)
def update_profile(
    payload: SaveAccountProfileRequest,
    session: Database,
    authorization: Annotated[str | None, Header()] = None,
) -> AccountUserResponse:
    try:
        account = require_authenticated_account(session, _bearer_token(authorization))
    except InvalidAuthSessionError as exc:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail=str(exc)) from exc
    user = save_account_profile(session, account, payload.facts)
    session.commit()
    return user


@router.delete("/profile", response_model=AccountUserResponse)
def remove_profile(
    session: Database,
    authorization: Annotated[str | None, Header()] = None,
) -> AccountUserResponse:
    try:
        account = require_authenticated_account(session, _bearer_token(authorization))
    except InvalidAuthSessionError as exc:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail=str(exc)) from exc
    user = clear_account_profile(session, account)
    session.commit()
    return user
