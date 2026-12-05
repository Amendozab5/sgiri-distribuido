"""Motor y sesión de SQLAlchemy.

Cada servicio declara sus modelos sobre `Base` y llama a `init_db()` al arrancar.
La URL cambia por variable de entorno: PostgreSQL en docker compose y SQLite en
las pruebas locales.
"""

from __future__ import annotations

from sqlalchemy import create_engine
from sqlalchemy.orm import DeclarativeBase, sessionmaker

from .config import settings

_argumentos = {"check_same_thread": False} if settings.es_sqlite else {}

engine = create_engine(
    settings.database_url,
    pool_pre_ping=True,
    connect_args=_argumentos,
    future=True,
)

SessionLocal = sessionmaker(bind=engine, autoflush=False, expire_on_commit=False)


class Base(DeclarativeBase):
    """Base declarativa común."""


def get_db():
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()


def init_db() -> None:
    Base.metadata.create_all(bind=engine)
