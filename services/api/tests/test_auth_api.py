"""Database-backed citizen authentication and profile persistence tests."""

from collections.abc import Generator

import pytest
from fastapi.testclient import TestClient
from sqlalchemy import create_engine, select
from sqlalchemy.orm import Session
from sqlalchemy.pool import StaticPool

from app.core.config import Settings
from app.db.base import Base
from app.db.models import UserAccount
from app.main import create_app


@pytest.fixture
def auth_client() -> Generator[tuple[TestClient, Session]]:
    engine = create_engine(
        "sqlite+pysqlite://", connect_args={"check_same_thread": False}, poolclass=StaticPool
    )
    Base.metadata.create_all(engine)
    settings = Settings(_env_file=None, APP_ENV="test", DATABASE_URL="sqlite+pysqlite://")
    with TestClient(create_app(settings, database_engine=engine)) as client, Session(engine) as db:
        yield client, db
    engine.dispose()


def test_signup_save_profile_signout_and_signin_restores_from_database(
    auth_client: tuple[TestClient, Session],
) -> None:
    client, db = auth_client

    created = client.post(
        "/api/v1/auth/signup",
        json={"name": "Asha Devi", "email": "Asha@Example.com", "password": "strongpassword123"},
    )
    assert created.status_code == 201
    token = created.json()["access_token"]
    assert created.json()["user"]["email"] == "asha@example.com"
    assert created.json()["user"]["full_name"] == "Asha Devi"
    assert created.json()["user"]["profile"] is None

    # Duplicate email is rejected
    dup = client.post(
        "/api/v1/auth/signup",
        json={"name": "Other", "email": "asha@example.com", "password": "strongpassword123"},
    )
    assert dup.status_code == 409

    # Save profile facts to database
    saved = client.put(
        "/api/v1/auth/profile",
        headers={"Authorization": f"Bearer {token}"},
        json={"facts": {"age": 24, "state_code": "KA", "occupation": "student"}},
    )
    assert saved.status_code == 200
    assert saved.json()["profile"]["facts"]["age"] == 24
    assert saved.json()["profile"]["facts"]["state_code"] == "KA"

    # Verify directly in database
    row = db.scalar(select(UserAccount).where(UserAccount.email == "asha@example.com"))
    assert row is not None
    assert row.profile_facts_json is not None
    assert row.profile_facts_json["facts"]["occupation"] == "student"

    # Sign out revokes bearer token
    signout_resp = client.post(
        "/api/v1/auth/signout", headers={"Authorization": f"Bearer {token}"}
    )
    assert signout_resp.status_code == 204
    assert (
        client.get("/api/v1/auth/me", headers={"Authorization": f"Bearer {token}"}).status_code
        == 401
    )

    # Wrong password rejected
    bad = client.post(
        "/api/v1/auth/signin",
        json={"email": "asha@example.com", "password": "wrongpassword"},
    )
    assert bad.status_code == 401

    # Sign back in restores saved profile from database
    signed_in = client.post(
        "/api/v1/auth/signin",
        json={"email": "asha@example.com", "password": "strongpassword123"},
    )
    assert signed_in.status_code == 200
    new_token = signed_in.json()["access_token"]
    assert signed_in.json()["user"]["profile"]["facts"]["age"] == 24
    assert signed_in.json()["user"]["profile"]["facts"]["state_code"] == "KA"

    # Clear profile
    cleared = client.delete(
        "/api/v1/auth/profile", headers={"Authorization": f"Bearer {new_token}"}
    )
    assert cleared.status_code == 200
    assert cleared.json()["profile"] is None
