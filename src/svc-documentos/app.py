"""svc-documentos — evidencias: bytes en disco, metadatos en la base."""

from __future__ import annotations

import hashlib
import os
import uuid
from contextlib import asynccontextmanager
from datetime import datetime, timezone

from fastapi import Depends, FastAPI, File, Form, UploadFile
from fastapi.responses import FileResponse
from sqlalchemy import Boolean, Column, DateTime, Integer, String
from sqlalchemy.orm import Session

from comun.config import settings
from comun.db import Base, SessionLocal, get_db, init_db
from comun.errors import CorrelationMiddleware, ProblemError, instalar_manejadores
from comun.security import Claims, require_user

UTC = timezone.utc
TIPOS = {"image/jpeg", "image/png", "application/pdf"}
MAXIMO = 5 * 1024 * 1024


def ahora() -> datetime:
    return datetime.now(UTC)


class Documento(Base):
    __tablename__ = "documentos"
    id = Column(String(36), primary_key=True)
    owner_type = Column(String(20), nullable=False)
    owner_id = Column(String(36), index=True, nullable=False)
    filename = Column(String(200), nullable=False)
    content_type = Column(String(80), nullable=False)
    size = Column(Integer, nullable=False)
    sha256 = Column(String(64), nullable=False)
    path = Column(String(400), nullable=False)
    created_at = Column(DateTime(timezone=True), default=ahora)
    deleted = Column(Boolean, default=False)


def _salida(d: Documento) -> dict:
    return {
        "id": d.id,
        "ownerType": d.owner_type,
        "ownerId": d.owner_id,
        "filename": d.filename,
        "contentType": d.content_type,
        "size": d.size,
        "sha256": d.sha256,
        "downloadUrl": f"/api/v1/documents/{d.id}/download",
        "createdAt": d.created_at.isoformat(),
    }


@asynccontextmanager
async def lifespan(_app: FastAPI):
    init_db()
    os.makedirs(settings.uploads_dir, exist_ok=True)
    yield


app = FastAPI(title="svc-documentos", version="1.0.0", lifespan=lifespan)
app.add_middleware(CorrelationMiddleware)
instalar_manejadores(app)


@app.get("/health")
def health():
    return {"status": "UP", "service": "svc-documentos"}


@app.post("/documents", status_code=201)
async def subir(
    owner_type: str = Form(..., alias="ownerType"),
    owner_id: str = Form(..., alias="ownerId"),
    file: UploadFile = File(...),
    db: Session = Depends(get_db),
    _claims: Claims = Depends(require_user),
):
    if owner_type not in ("TICKET", "VISIT", "CLIENT"):
        raise ProblemError(400, "VALIDATION_ERROR", "Tipo de dueño inválido", "ownerType no es válido.")
    if file.content_type not in TIPOS:
        raise ProblemError(415, "UNSUPPORTED_MEDIA_TYPE", "Formato no permitido", "Solo JPG, PNG o PDF.")
    contenido = await file.read()
    if len(contenido) > MAXIMO:
        raise ProblemError(413, "FILE_TOO_LARGE", "Archivo demasiado grande", "El máximo es 5 MB.")
    documento_id = str(uuid.uuid4())
    destino = os.path.join(settings.uploads_dir, documento_id)
    with open(destino, "wb") as fh:
        fh.write(contenido)
    documento = Documento(
        id=documento_id,
        owner_type=owner_type,
        owner_id=owner_id,
        filename=file.filename or "evidencia",
        content_type=file.content_type,
        size=len(contenido),
        sha256=hashlib.sha256(contenido).hexdigest(),
        path=destino,
    )
    db.add(documento)
    db.commit()
    return _salida(documento)


@app.get("/documents/demo")
def demo(_claims: Claims = Depends(require_user)):
    """Documento de demostración para la prueba de humo del gateway."""
    return {
        "id": "demo",
        "ownerType": "TICKET",
        "ownerId": "00000000-0000-0000-0000-000000000001",
        "filename": "evidencia-01.jpg",
        "contentType": "image/jpeg",
        "size": 184320,
        "sha256": "9f2c1a",
        "downloadUrl": "/api/v1/documents/demo/download",
        "createdAt": "2026-12-02T15:00:00+00:00",
    }


@app.get("/documents/{document_id}")
def obtener(document_id: str, db: Session = Depends(get_db), _claims: Claims = Depends(require_user)):
    documento = (
        db.query(Documento).filter(Documento.id == document_id, Documento.deleted.is_(False)).first()
    )
    if documento is None:
        raise ProblemError(404, "RESOURCE_NOT_FOUND", "Documento no encontrado", "No existe el documento.")
    return _salida(documento)


@app.get("/documents/{document_id}/download")
def descargar(document_id: str, db: Session = Depends(get_db), _claims: Claims = Depends(require_user)):
    documento = (
        db.query(Documento).filter(Documento.id == document_id, Documento.deleted.is_(False)).first()
    )
    if documento is None or not os.path.exists(documento.path):
        raise ProblemError(404, "RESOURCE_NOT_FOUND", "Documento no encontrado", "No existe el archivo.")
    return FileResponse(documento.path, media_type=documento.content_type, filename=documento.filename)


@app.delete("/documents/{document_id}", status_code=204)
def eliminar(document_id: str, db: Session = Depends(get_db), _claims: Claims = Depends(require_user)):
    documento = db.query(Documento).filter(Documento.id == document_id).first()
    if documento is None:
        raise ProblemError(404, "RESOURCE_NOT_FOUND", "Documento no encontrado", "No existe el documento.")
    documento.deleted = True
    db.commit()
    return None
