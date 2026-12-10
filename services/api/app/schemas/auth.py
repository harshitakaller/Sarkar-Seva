"""Request and response schemas for database-backed citizen accounts."""

from datetime import datetime
from uuid import UUID

from pydantic import BaseModel, Field, field_validator

from app.schemas.common import ContractModel
from app.schemas.profile import ProfileFacts


class StoredAccountProfile(ContractModel):
    version: int = 1
    facts: ProfileFacts
    confirmed_at: datetime


class SignUpRequest(ContractModel):
    name: str = Field(min_length=1, max_length=200)
    email: str = Field(min_length=3, max_length=255)
    password: str = Field(min_length=8, max_length=128)

    @field_validator("name")
    @classmethod
    def clean_name(cls, value: str) -> str:
        cleaned = value.strip()
        if not cleaned:
            raise ValueError("Enter your name.")
        return cleaned

    @field_validator("email")
    @classmethod
    def clean_email(cls, value: str) -> str:
        cleaned = value.strip().casefold()
        if "@" not in cleaned or "." not in cleaned.split("@", 1)[-1]:
            raise ValueError("Enter a valid email address.")
        return cleaned


class SignInRequest(ContractModel):
    email: str = Field(min_length=3, max_length=255)
    password: str = Field(min_length=1, max_length=128)

    @field_validator("email")
    @classmethod
    def clean_email(cls, value: str) -> str:
        return value.strip().casefold()


class SaveAccountProfileRequest(ContractModel):
    facts: ProfileFacts


class AccountUserResponse(BaseModel):
    id: UUID
    email: str
    full_name: str
    profile: StoredAccountProfile | None = None


class AuthTokenResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user: AccountUserResponse
