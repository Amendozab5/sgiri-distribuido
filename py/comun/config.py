"""Configuración por variables de entorno.

Ningún valor sensible vive en el repositorio: las claves JWT se generan en un
volumen y las contraseñas llegan desde `.env` (que no se versiona).
"""

from __future__ import annotations

import os
from dataclasses import dataclass


def _entero(nombre: str, defecto: int) -> int:
    try:
        return int(os.getenv(nombre, str(defecto)))
    except ValueError:
        return defecto


@dataclass(frozen=True)
class Settings:
    service_name: str
    database_url: str
    jwt_private_key_path: str
    jwt_public_key_path: str
    jwt_issuer: str
    jwt_audience: str
    access_ttl: int
    refresh_ttl: int
    rabbitmq_url: str
    directorio_url: str
    notificaciones_url: str
    seed_password: str
    uploads_dir: str
    entorno: str

    @property
    def es_sqlite(self) -> bool:
        return self.database_url.startswith("sqlite")


settings = Settings(
    service_name=os.getenv("SERVICE_NAME", "servicio"),
    database_url=os.getenv("DATABASE_URL", "sqlite:///./data.db"),
    jwt_private_key_path=os.getenv("JWT_PRIVATE_KEY_PATH", "/run/privadas/jwt_private.pem"),
    jwt_public_key_path=os.getenv("JWT_PUBLIC_KEY_PATH", "/run/claves/jwt_public.pem"),
    jwt_issuer=os.getenv("JWT_ISSUER", "sgiri-identidad"),
    jwt_audience=os.getenv("JWT_AUDIENCE", "sgiri-api"),
    access_ttl=_entero("ACCESS_TOKEN_TTL_SECONDS", 900),
    refresh_ttl=_entero("REFRESH_TOKEN_TTL_SECONDS", 604800),
    rabbitmq_url=os.getenv("RABBITMQ_URL", ""),
    directorio_url=os.getenv("DIRECTORIO_URL", "http://localhost:8003"),
    notificaciones_url=os.getenv("NOTIFICACIONES_URL", "http://localhost:8004"),
    seed_password=os.getenv("SEED_PASSWORD", ""),
    uploads_dir=os.getenv("UPLOADS_DIR", "/data/documentos"),
    entorno=os.getenv("ENTORNO", "demo"),
)
