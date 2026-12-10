"""Database engine and unit-of-work session construction."""

from collections.abc import Iterator
from typing import Any

from sqlalchemy import Engine, create_engine, event
from sqlalchemy.orm import Session, sessionmaker

from app.core.config import Settings, get_settings


def create_database_engine(settings: Settings | None = None) -> Engine:
    """Create a pooled synchronous SQLAlchemy engine."""

    runtime_settings = settings or get_settings()
    url = runtime_settings.database_url
    if url.startswith("sqlite"):
        engine = create_engine(url, pool_pre_ping=True)
        if not url.endswith(":memory:") and url != "sqlite+pysqlite://":

            @event.listens_for(engine, "connect")
            def _configure_sqlite(dbapi_connection: Any, _: Any) -> None:
                cursor = dbapi_connection.cursor()
                cursor.execute("PRAGMA journal_mode=WAL")
                cursor.execute("PRAGMA synchronous=NORMAL")
                cursor.execute("PRAGMA cache_size=-32000")
                cursor.execute("PRAGMA temp_store=MEMORY")
                cursor.execute("PRAGMA busy_timeout=5000")
                cursor.close()

        return engine
    return create_engine(
        url,
        pool_pre_ping=True,
        pool_size=5,
        max_overflow=10,
        pool_recycle=300,
    )


def create_session_factory(engine: Engine) -> sessionmaker[Session]:
    """Create sessions that retain loaded values after transaction commits."""

    return sessionmaker(bind=engine, autoflush=False, expire_on_commit=False)


def session_dependency(factory: sessionmaker[Session]) -> Iterator[Session]:
    """Yield a request-scoped session and always release its connection."""

    with factory() as session:
        yield session
