"""Contraseñas, tokens JWT RS256 y dependencias de autorización."""

from __future__ import annotations

import hashlib
import secrets
import uuid
from dataclasses import dataclass
from datetime import datetime, timedelta, timezone

import bcrypt
import jwt as pyjwt
from fastapi import Depends, Request
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from .config import settings
from .errors import ProblemError

esquema_portador = HTTPBearer(auto_error=False)
_cache_claves: dict[str, bytes] = {}


def hash_password(contrasena: str) -> str:
    return bcrypt.hashpw(contrasena.encode("utf-8"), bcrypt.gensalt(rounds=12)).decode("utf-8")


def verificar_password(contrasena: str, hash_guardado: str) -> bool:
    try:
        return bcrypt.checkpw(contrasena.encode("utf-8"), hash_guardado.encode("utf-8"))
    except (ValueError, TypeError):
        return False


def _leer_clave(ruta: str) -> bytes:
    if ruta not in _cache_claves:
        try:
            with open(ruta, "rb") as fh:
                _cache_claves[ruta] = fh.read()
        except OSError as exc:
            raise ProblemError(
                503,
                "DEPENDENCY_UNAVAILABLE",
                "Claves JWT no disponibles",
                f"No se pudo leer la clave en {ruta}.",
            ) from exc
    return _cache_claves[ruta]


@dataclass(frozen=True)
class Claims:
    sub: str
    role: str
    jti: str
    exp: int


def crear_access_token(usuario_id: str, rol: str, nombre: str = "") -> str:
    ahora = datetime.now(timezone.utc)
    payload = {
        "sub": usuario_id,
        "role": rol,
        "name": nombre,
        "iss": settings.jwt_issuer,
        "aud": settings.jwt_audience,
        "iat": ahora,
        "exp": ahora + timedelta(seconds=settings.access_ttl),
        "jti": str(uuid.uuid4()),
    }
    return pyjwt.encode(payload, _leer_clave(settings.jwt_private_key_path), algorithm="RS256")


def decodificar_token(token: str) -> Claims:
    try:
        payload = pyjwt.decode(
            token,
            _leer_clave(settings.jwt_public_key_path),
            algorithms=["RS256"],
            audience=settings.jwt_audience,
            issuer=settings.jwt_issuer,
            options={"require": ["exp", "iat", "sub", "iss", "aud"]},
        )
    except pyjwt.ExpiredSignatureError as exc:
        raise ProblemError(401, "TOKEN_EXPIRED", "Token expirado", "Renueve el token con /auth/refresh.") from exc
    except pyjwt.InvalidTokenError as exc:
        raise ProblemError(401, "TOKEN_INVALID", "Token inválido", "La firma o los claims no son válidos.") from exc
    return Claims(
        sub=str(payload["sub"]),
        role=str(payload.get("role", "")),
        jti=str(payload.get("jti", "")),
        exp=int(payload["exp"]),
    )


async def require_user(
    request: Request,
    credenciales: HTTPAuthorizationCredentials | None = Depends(esquema_portador),
) -> Claims:
    if credenciales is None or credenciales.scheme.lower() != "bearer":
        raise ProblemError(401, "TOKEN_INVALID", "No autenticado", "Falta el encabezado Authorization.")
    return decodificar_token(credenciales.credentials)


def require_roles(*roles: str):
    async def dependencia(claims: Claims = Depends(require_user)) -> Claims:
        if claims.role not in roles:
            raise ProblemError(
                403,
                "ROLE_FORBIDDEN",
                "Acceso denegado",
                f"El rol {claims.role} no puede ejecutar esta operación.",
            )
        return claims

    return dependencia


def crear_refresh_token() -> tuple[str, str]:
    """Devuelve (token en claro, hash) y guarda solo el hash."""
    token = secrets.token_urlsafe(48)
    return token, hashlib.sha256(token.encode("utf-8")).hexdigest()


def hash_refresh(token: str) -> str:
    return hashlib.sha256(token.encode("utf-8")).hexdigest()
