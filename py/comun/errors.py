"""Formato único de errores (RFC 7807) y correlación entre servicios."""

from __future__ import annotations

import logging
import uuid
from typing import Any

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException as StarletteHTTPException
from starlette.middleware.base import BaseHTTPMiddleware

log = logging.getLogger("sgiri.errores")


class ProblemError(Exception):
    """Error de dominio que se serializa como application/problem+json."""

    def __init__(
        self,
        status: int,
        code: str,
        title: str,
        detail: str,
        errors: list[dict[str, str]] | None = None,
    ) -> None:
        super().__init__(detail)
        self.status = status
        self.code = code
        self.title = title
        self.detail = detail
        self.errors = errors or []


class CorrelationMiddleware(BaseHTTPMiddleware):
    """Propaga X-Correlation-Id; si no llega, genera uno."""

    async def dispatch(self, request: Request, call_next):
        correlacion = request.headers.get("X-Correlation-Id") or str(uuid.uuid4())
        request.state.correlation_id = correlacion
        respuesta = await call_next(request)
        respuesta.headers["X-Correlation-Id"] = correlacion
        return respuesta


def _cuerpo(request: Request, status: int, code: str, title: str, detail: str, errors=None):
    correlacion = getattr(request.state, "correlation_id", str(uuid.uuid4()))
    cuerpo: dict[str, Any] = {
        "type": f"https://errors.sgiri.example/{code.lower()}",
        "title": title,
        "status": status,
        "detail": detail,
        "instance": request.url.path,
        "code": code,
        "correlationId": correlacion,
    }
    if errors:
        cuerpo["errors"] = errors
    return JSONResponse(
        status_code=status,
        content=cuerpo,
        media_type="application/problem+json",
        headers={"X-Correlation-Id": correlacion},
    )


def _codigo_para(status: int) -> str:
    return {
        400: "VALIDATION_ERROR",
        401: "TOKEN_INVALID",
        403: "ROLE_FORBIDDEN",
        404: "RESOURCE_NOT_FOUND",
        409: "CONFLICT",
        422: "VALIDATION_ERROR",
        429: "RATE_LIMITED",
        503: "DEPENDENCY_UNAVAILABLE",
        504: "UPSTREAM_TIMEOUT",
    }.get(status, "INTERNAL_ERROR")


def instalar_manejadores(app: FastAPI) -> None:
    @app.exception_handler(ProblemError)
    async def _problem(request: Request, exc: ProblemError):
        return _cuerpo(request, exc.status, exc.code, exc.title, exc.detail, exc.errors)

    @app.exception_handler(RequestValidationError)
    async def _validacion(request: Request, exc: RequestValidationError):
        errores = [
            {"field": ".".join(str(p) for p in e.get("loc", [])[1:]), "message": e.get("msg", "")}
            for e in exc.errors()
        ]
        return _cuerpo(
            request,
            400,
            "VALIDATION_ERROR",
            "Solicitud inválida",
            "Uno o más campos no cumplen el contrato.",
            errores,
        )

    @app.exception_handler(StarletteHTTPException)
    async def _http(request: Request, exc: StarletteHTTPException):
        return _cuerpo(
            request,
            exc.status_code,
            _codigo_para(exc.status_code),
            "Error HTTP",
            str(exc.detail),
        )

    @app.exception_handler(Exception)
    async def _inesperado(request: Request, exc: Exception):
        log.exception("error no controlado", exc_info=exc)
        return _cuerpo(
            request,
            500,
            "INTERNAL_ERROR",
            "Error interno",
            "No se pudo completar la operación.",
        )
