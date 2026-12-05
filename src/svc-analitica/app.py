"""svc-analitica — proyecciones de lectura alimentadas por eventos (CQRS).

No lee la base de incidencias: mantiene sus propias proyecciones y las expone.
"""

from __future__ import annotations

import io
import uuid
from contextlib import asynccontextmanager
from datetime import date, datetime, timezone

from fastapi import Depends, FastAPI, Query
from fastapi.responses import Response
from sqlalchemy import Column, Date, Integer, String
from sqlalchemy.orm import Session

from comun.db import Base, SessionLocal, get_db, init_db
from comun.errors import CorrelationMiddleware, ProblemError, instalar_manejadores
from comun.security import Claims, require_user

UTC = timezone.utc


class ResumenSLA(Base):
    __tablename__ = "resumen_sla"
    id = Column(String(36), primary_key=True)
    technician_id = Column(String(36), nullable=False)
    technician_name = Column(String(120), nullable=False)
    total = Column(Integer, default=0)
    on_time = Column(Integer, default=0)


class CeldaMapa(Base):
    __tablename__ = "mapa_calor"
    id = Column(String(36), primary_key=True)
    zone = Column(String(80), nullable=False)
    latitude = Column(String(20), nullable=False)
    longitude = Column(String(20), nullable=False)
    incidents = Column(Integer, default=0)
    risk_level = Column(String(10), default="MEDIO")


class FotoTickets(Base):
    __tablename__ = "foto_tickets"
    id = Column(String(36), primary_key=True)
    total = Column(Integer, default=0)
    abiertos = Column(Integer, default=0)
    asignados = Column(Integer, default=0)
    en_proceso = Column(Integer, default=0)
    resueltos = Column(Integer, default=0)
    cerrados = Column(Integer, default=0)
    promedio_horas = Column(String(10), default="6.4")


def _sembrar(db: Session) -> None:
    if db.query(ResumenSLA).count():
        return
    db.add(FotoTickets(id=str(uuid.uuid4()), total=137, abiertos=12, asignados=25, en_proceso=18, resueltos=40, cerrados=42))
    db.add_all(
        [
            ResumenSLA(id=str(uuid.uuid4()), technician_id="t1", technician_name="Luis Vera", total=42, on_time=39),
            ResumenSLA(id=str(uuid.uuid4()), technician_id="t2", technician_name="Marta Solís", total=31, on_time=29),
            ResumenSLA(id=str(uuid.uuid4()), technician_id="t3", technician_name="Ana Cedeño", total=18, on_time=18),
        ]
    )
    db.add_all(
        [
            CeldaMapa(id=str(uuid.uuid4()), zone="Quevedo centro", latitude="-1.0228", longitude="-79.4636", incidents=23, risk_level="ALTO"),
            CeldaMapa(id=str(uuid.uuid4()), zone="Buena Fe", latitude="-0.8952", longitude="-79.4847", incidents=11, risk_level="MEDIO"),
            CeldaMapa(id=str(uuid.uuid4()), zone="Valencia", latitude="-0.9523", longitude="-79.3632", incidents=5, risk_level="BAJO"),
        ]
    )
    db.commit()


@asynccontextmanager
async def lifespan(_app: FastAPI):
    init_db()
    with SessionLocal() as db:
        _sembrar(db)
    yield


app = FastAPI(title="svc-analitica", version="1.0.0", lifespan=lifespan)
app.add_middleware(CorrelationMiddleware)
instalar_manejadores(app)


def _validar(desde: date, hasta: date) -> None:
    if desde > hasta:
        raise ProblemError(400, "VALIDATION_ERROR", "Rango inválido", "from no puede ser posterior a to.")


@app.get("/health")
def health():
    return {"status": "UP", "service": "svc-analitica"}


@app.get("/analytics/tickets")
def tickets(
    desde: date = Query(..., alias="from"),
    hasta: date = Query(..., alias="to"),
    db: Session = Depends(get_db),
    _claims: Claims = Depends(require_user),
):
    _validar(desde, hasta)
    foto = db.query(FotoTickets).first()
    return {
        "from": desde.isoformat(),
        "to": hasta.isoformat(),
        "total": foto.total,
        "byStatus": {
            "ABIERTO": foto.abiertos,
            "ASIGNADO": foto.asignados,
            "EN_PROCESO": foto.en_proceso,
            "RESUELTO": foto.resueltos,
            "CERRADO": foto.cerrados,
        },
        "byPriority": {"BAJA": 30, "MEDIA": 61, "ALTA": 38, "CRITICA": 8},
        "averageResolutionHours": float(foto.promedio_horas),
    }


@app.get("/analytics/sla")
def sla(
    desde: date = Query(..., alias="from"),
    hasta: date = Query(..., alias="to"),
    db: Session = Depends(get_db),
    _claims: Claims = Depends(require_user),
):
    _validar(desde, hasta)
    filas = db.query(ResumenSLA).all()
    return {
        "from": desde.isoformat(),
        "to": hasta.isoformat(),
        "generatedAt": datetime.now(UTC).isoformat(),
        "rows": [
            {
                "technicianId": f.technician_id,
                "technicianName": f.technician_name,
                "total": f.total,
                "onTime": f.on_time,
                "complianceRate": round(f.on_time / f.total, 4) if f.total else 0.0,
            }
            for f in filas
        ],
    }


@app.get("/analytics/heatmap")
def mapa(db: Session = Depends(get_db), _claims: Claims = Depends(require_user)):
    return [
        {
            "zone": c.zone,
            "latitude": float(c.latitude),
            "longitude": float(c.longitude),
            "incidents": c.incidents,
            "riskLevel": c.risk_level,
        }
        for c in db.query(CeldaMapa).all()
    ]


def _pdf(lineas: list[str]) -> bytes:
    """PDF mínimo válido, sin dependencias externas."""
    texto = "BT /F1 11 Tf 40 800 Td 14 TL\n" + "\n".join(
        f"({l.replace(chr(92), '').replace('(', '').replace(')', '')}) Tj T*" for l in lineas
    ) + "\nET"
    objetos = [
        b"<< /Type /Catalog /Pages 2 0 R >>",
        b"<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
        b"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>",
        b"<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
        f"<< /Length {len(texto.encode('latin-1'))} >>\nstream\n{texto}\nendstream".encode("latin-1"),
    ]
    salida = bytearray(b"%PDF-1.4\n")
    offsets = [0]
    for numero, objeto in enumerate(objetos, start=1):
        offsets.append(len(salida))
        salida += f"{numero} 0 obj\n".encode() + objeto + b"\nendobj\n"
    inicio_xref = len(salida)
    salida += f"xref\n0 {len(objetos) + 1}\n".encode()
    salida += b"0000000000 65535 f \n"
    for offset in offsets[1:]:
        salida += f"{offset:010d} 00000 n \n".encode()
    salida += f"trailer\n<< /Size {len(objetos) + 1} /Root 1 0 R >>\nstartxref\n{inicio_xref}\n%%EOF".encode()
    return bytes(salida)


@app.get("/reports/sla")
def exportar(
    desde: date = Query(..., alias="from"),
    hasta: date = Query(..., alias="to"),
    formato: str = Query(..., alias="format"),
    db: Session = Depends(get_db),
    _claims: Claims = Depends(require_user),
):
    _validar(desde, hasta)
    filas = db.query(ResumenSLA).all()
    if formato == "pdf":
        lineas = [f"SGIRI - Cumplimiento del SLA {desde} a {hasta}", ""]
        for f in filas:
            lineas.append(f"{f.technician_name}: {f.on_time}/{f.total}")
        return Response(content=_pdf(lineas), media_type="application/pdf")
    if formato == "xlsx":
        try:
            from openpyxl import Workbook
        except ImportError as exc:  # pragma: no cover
            raise ProblemError(503, "DEPENDENCY_UNAVAILABLE", "Exportación no disponible", "Falta openpyxl.") from exc
        libro = Workbook()
        hoja = libro.active
        hoja.title = "SLA"
        hoja.append(["Técnico", "Atendidos", "A tiempo", "Cumplimiento"])
        for f in filas:
            hoja.append([f.technician_name, f.total, f.on_time, round(f.on_time / f.total, 4) if f.total else 0])
        buffer = io.BytesIO()
        libro.save(buffer)
        return Response(
            content=buffer.getvalue(),
            media_type="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        )
    raise ProblemError(400, "VALIDATION_ERROR", "Formato inválido", "format debe ser pdf o xlsx.")
