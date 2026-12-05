"""Mensajería asíncrona con RabbitMQ.

Envoltorio mínimo sobre pika: publica eventos de dominio en el exchange
`sgiri.eventos` (topic, durable) y consume desde una cola durable con cola de
mensajes muertos. Si RabbitMQ no está configurado, el servicio sigue operando:
la mensajería es un efecto secundario, no el camino crítico.
"""

from __future__ import annotations

import json
import logging
import threading
import time
import uuid
from datetime import datetime, timezone
from typing import Callable

import pika

from .config import settings

log = logging.getLogger("sgiri.eventos")
EXCHANGE = "sgiri.eventos"
DLX = "sgiri.dlx"


def _parametros() -> pika.URLParameters:
    parametros = pika.URLParameters(settings.rabbitmq_url)
    parametros.socket_timeout = 3
    parametros.blocked_connection_timeout = 3
    return parametros


def publicar(tipo: str, datos: dict, productor: str | None = None) -> bool:
    """Publica un evento. Devuelve False si el broker no está disponible."""
    if not settings.rabbitmq_url:
        return False
    sobre = {
        "eventId": str(uuid.uuid4()),
        "eventType": tipo,
        "occurredAt": datetime.now(timezone.utc).isoformat(),
        "producer": productor or settings.service_name,
        "version": 1,
        "data": datos,
    }
    try:
        conexion = pika.BlockingConnection(_parametros())
        canal = conexion.channel()
        canal.exchange_declare(exchange=EXCHANGE, exchange_type="topic", durable=True)
        canal.basic_publish(
            exchange=EXCHANGE,
            routing_key=tipo,
            body=json.dumps(sobre, ensure_ascii=False).encode("utf-8"),
            properties=pika.BasicProperties(
                content_type="application/json",
                delivery_mode=2,
                message_id=sobre["eventId"],
            ),
        )
        conexion.close()
        return True
    except Exception as exc:  # noqa: BLE001
        log.warning("no se pudo publicar %s: %s", tipo, exc)
        return False


def consumir(
    cola: str,
    claves: list[str],
    manejador: Callable[[dict], None],
    detener: threading.Event | None = None,
) -> None:
    """Bucle de consumo con reconexión; pensado para un hilo demonio."""
    detener = detener or threading.Event()
    while not detener.is_set():
        try:
            conexion = pika.BlockingConnection(_parametros())
            canal = conexion.channel()
            canal.exchange_declare(exchange=EXCHANGE, exchange_type="topic", durable=True)
            canal.exchange_declare(exchange=DLX, exchange_type="fanout", durable=True)
            canal.queue_declare(
                queue=cola,
                durable=True,
                arguments={"x-dead-letter-exchange": DLX},
            )
            for clave in claves:
                canal.queue_bind(queue=cola, exchange=EXCHANGE, routing_key=clave)
            canal.basic_qos(prefetch_count=10)
            log.info("consumiendo %s desde %s", cola, claves)
            for metodo, _propiedades, cuerpo in canal.consume(cola, inactivity_timeout=1):
                if cuerpo is None:
                    continue
                try:
                    manejador(json.loads(cuerpo.decode("utf-8")))
                    canal.basic_ack(metodo.delivery_tag)
                except Exception as exc:  # noqa: BLE001
                    log.exception("evento rechazado: %s", exc)
                    canal.basic_nack(metodo.delivery_tag, requeue=False)
        except Exception as exc:  # noqa: BLE001
            log.warning("sin conexión al broker (%s); reintento en 3 s", exc)
            time.sleep(3)
