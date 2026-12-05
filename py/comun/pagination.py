"""Paginación uniforme: page/pageSize, máximo 100, respuesta con meta."""

from __future__ import annotations

from fastapi import Query
from sqlalchemy.orm import Query as ConsultaORM


def parametros(
    page: int = Query(1, ge=1, description="Número de página, desde 1"),
    page_size: int = Query(20, ge=1, le=100, alias="pageSize", description="Tamaño de página"),
) -> tuple[int, int]:
    return page, page_size


def meta(total: int, page: int, page_size: int) -> dict[str, int]:
    return {
        "page": page,
        "pageSize": page_size,
        "total": total,
        "totalPages": (total + page_size - 1) // page_size if total else 0,
    }


def paginar(consulta: ConsultaORM, page: int, page_size: int):
    total = consulta.count()
    filas = consulta.offset((page - 1) * page_size).limit(page_size).all()
    return filas, meta(total, page, page_size)
