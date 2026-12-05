"""Llamadas síncronas entre servicios con tiempo límite, reintentos y disyuntor."""

from __future__ import annotations

import threading
import time
from typing import Any

import httpx

from .errors import ProblemError


class CircuitoAbierto(Exception):
    pass


class Disyuntor:
    """Disyuntor simple: cerrado, abierto y semiabierto."""

    def __init__(self, nombre: str, umbral: int = 5, recuperacion: float = 15.0) -> None:
        self.nombre = nombre
        self.umbral = umbral
        self.recuperacion = recuperacion
        self.fallos = 0
        self.abierto_hasta = 0.0
        self._lock = threading.Lock()

    def permitir(self) -> bool:
        with self._lock:
            if self.abierto_hasta == 0.0:
                return True
            if time.monotonic() >= self.abierto_hasta:
                # semiabierto: deja pasar una llamada de prueba
                self.abierto_hasta = 0.0
                self.fallos = self.umbral - 1
                return True
            return False

    def exito(self) -> None:
        with self._lock:
            self.fallos = 0
            self.abierto_hasta = 0.0

    def fallo(self) -> None:
        with self._lock:
            self.fallos += 1
            if self.fallos >= self.umbral:
                self.abierto_hasta = time.monotonic() + self.recuperacion


_DISYUNTORES: dict[str, Disyuntor] = {}
_LOCK = threading.Lock()


def disyuntor(nombre: str) -> Disyuntor:
    with _LOCK:
        if nombre not in _DISYUNTORES:
            _DISYUNTORES[nombre] = Disyuntor(nombre)
        return _DISYUNTORES[nombre]


def llamar_json(
    metodo: str,
    url: str,
    *,
    cabeceras: dict[str, str] | None = None,
    json: Any = None,
    timeout: float = 2.0,
    reintentos: int = 2,
    nombre_circuito: str | None = None,
) -> Any:
    """Llama a otro servicio y degrada con 503/504 en vez de propagar el fallo."""
    circuito = disyuntor(nombre_circuito or url)
    if not circuito.permitir():
        raise ProblemError(
            503,
            "DEPENDENCY_UNAVAILABLE",
            "Servicio no disponible",
            "El disyuntor está abierto; se evita saturar al servicio que falla.",
        )

    último_error: Exception | None = None
    for intento in range(reintentos + 1):
        try:
            with httpx.Client(timeout=timeout) as cliente:
                respuesta = cliente.request(metodo, url, headers=cabeceras, json=json)
            if respuesta.status_code >= 500:
                raise httpx.HTTPStatusError("error del proveedor", request=respuesta.request, response=respuesta)
            circuito.exito()
            return respuesta.json() if respuesta.content else None
        except httpx.TimeoutException as exc:
            último_error = exc
            circuito.fallo()
        except httpx.HTTPStatusError as exc:
            circuito.fallo()
            if intento == reintentos:
                raise ProblemError(
                    503,
                    "DEPENDENCY_UNAVAILABLE",
                    "Servicio no disponible",
                    f"El servicio respondió {exc.response.status_code}.",
                ) from exc
        except httpx.HTTPError as exc:
            último_error = exc
            circuito.fallo()
        if intento < reintentos:
            time.sleep(0.15 * (2**intento))

    if isinstance(último_error, httpx.TimeoutException):
        raise ProblemError(
            504,
            "UPSTREAM_TIMEOUT",
            "Tiempo de espera agotado",
            "El servicio no respondió dentro de los 2 s.",
        )
    raise ProblemError(
        503,
        "DEPENDENCY_UNAVAILABLE",
        "Servicio no disponible",
        "No se pudo contactar al servicio dependiente.",
    )
