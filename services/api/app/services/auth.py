"""Database-backed citizen authentication and profile persistence."""

import hashlib
import hmac
import os
import secrets
from datetime import UTC, datetime, timedelta
from typing import Any

from sqlalchemy import delete, select
from sqlalchemy.orm import Session

from app.db.models import AuthSession, UserAccount
from app.schemas.auth import AccountUserResponse, StoredAccountProfile
from app.schemas.profile import ProfileFacts

_PBKDF2_ITERATIONS = 210_000
_SESSION_TTL = timedelta(days=30)


class AccountAlreadyExistsError(ValueError):
    """Raised when registering with an already-registered email address."""


class InvalidCredentialsError(ValueError):
    """Raised when email or password does not match any account."""


class InvalidAuthSessionError(LookupError):
    """Raised when a bearer token is missing, invalid, or expired."""


def _hash_password(password: str) -> str:
    salt = os.urandom(16)
    digest = hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt, _PBKDF2_ITERATIONS)
    return f"pbkdf2_sha256${_PBKDF2_ITERATIONS}${salt.hex()}${digest.hex()}"


def _verify_password(password: str, encoded: str) -> bool:
    try:
        scheme, iters_s, salt_hex, expected_hex = encoded.split("$", 3)
        if scheme != "pbkdf2_sha256":
            return False
        iterations = int(iters_s)
        salt = bytes.fromhex(salt_hex)
        expected = bytes.fromhex(expected_hex)
    except (ValueError, TypeError):
        return False
    actual = hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt, iterations)
    return hmac.compare_digest(actual, expected)


def _hash_token(raw_token: str) -> str:
    return hashlib.sha256(raw_token.encode("utf-8")).hexdigest()


def _as_utc(value: datetime) -> datetime:
    if value.tzinfo is None:
        return value.replace(tzinfo=UTC)
    return value.astimezone(UTC)


def _to_user_response(account: UserAccount) -> AccountUserResponse:
    profile: StoredAccountProfile | None = None
    raw = account.profile_facts_json
    if isinstance(raw, dict):
        facts_raw = raw.get("facts")
        confirmed_raw = raw.get("confirmed_at") or (
            account.profile_confirmed_at.isoformat() if account.profile_confirmed_at else None
        )
        if isinstance(facts_raw, dict) and confirmed_raw:
            profile = StoredAccountProfile(
                version=int(raw.get("version", 1)),
                facts=ProfileFacts.model_validate(facts_raw),
                confirmed_at=datetime.fromisoformat(str(confirmed_raw)),
            )
    return AccountUserResponse(
        id=account.id,
        email=account.email,
        full_name=account.full_name,
        profile=profile,
    )


def _issue_session(session: Session, account: UserAccount) -> str:
    raw_token = secrets.token_urlsafe(32)
    now = datetime.now(UTC)
    session.add(
        AuthSession(
            user_id=account.id,
            token_hash=_hash_token(raw_token),
            expires_at=now + _SESSION_TTL,
            created_at=now,
        )
    )
    session.flush()
    return raw_token


def register_account(
    session: Session, *, name: str, email: str, password: str
) -> tuple[str, AccountUserResponse]:
    existing = session.scalar(select(UserAccount).where(UserAccount.email == email))
    if existing is not None:
        raise AccountAlreadyExistsError("An account with this email already exists.")
    account = UserAccount(
        email=email,
        full_name=name,
        password_hash=_hash_password(password),
    )
    session.add(account)
    session.flush()
    token = _issue_session(session, account)
    return token, _to_user_response(account)


def authenticate_account(
    session: Session, *, email: str, password: str
) -> tuple[str, AccountUserResponse]:
    account = session.scalar(select(UserAccount).where(UserAccount.email == email))
    if account is None or not _verify_password(password, account.password_hash):
        raise InvalidCredentialsError("Incorrect email or password.")
    token = _issue_session(session, account)
    return token, _to_user_response(account)


def require_authenticated_account(session: Session, raw_token: str) -> UserAccount:
    if not raw_token:
        raise InvalidAuthSessionError("Sign in required.")
    token_hash = _hash_token(raw_token)
    auth_session = session.scalar(
        select(AuthSession).where(AuthSession.token_hash == token_hash)
    )
    now = datetime.now(UTC)
    if auth_session is None or _as_utc(auth_session.expires_at) <= now:
        raise InvalidAuthSessionError("Your sign-in session expired.")
    account = session.get(UserAccount, auth_session.user_id)
    if account is None:
        raise InvalidAuthSessionError("Account not found.")
    return account


def sign_out_token(session: Session, raw_token: str) -> None:
    if not raw_token:
        return
    session.execute(
        delete(AuthSession).where(AuthSession.token_hash == _hash_token(raw_token))
    )
    session.flush()


def get_account_response(account: UserAccount) -> AccountUserResponse:
    return _to_user_response(account)


def save_account_profile(
    session: Session, account: UserAccount, facts: ProfileFacts
) -> AccountUserResponse:
    now = datetime.now(UTC)
    payload: dict[str, Any] = {
        "version": 1,
        "facts": facts.model_dump(),
        "confirmed_at": now.isoformat(),
    }
    account.profile_facts_json = payload
    account.profile_confirmed_at = now
    account.updated_at = now
    session.flush()
    return _to_user_response(account)


def clear_account_profile(session: Session, account: UserAccount) -> AccountUserResponse:
    now = datetime.now(UTC)
    account.profile_facts_json = None
    account.profile_confirmed_at = None
    account.updated_at = now
    session.flush()
    return _to_user_response(account)
