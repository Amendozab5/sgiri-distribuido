"""
Servicio de incidencias (consumidor) - puerto 8082

Demuestra la comunicacion sincronica REST/JSON que decide el ADR-002 con
mecanismos de resiliencia: timeout explicito, reintentos con espera exponencial
y circuit breaker.

Si el servicio de tecnicos no responde o el circuito esta abierto, responde 503
con un mensaje de dominio, no un 500 con traza (mitigacion de R-03 de FORM-AC-01).

Ejecutar:  python app.py
Probar:    curl -i http://localhost:8082/api/incidencias/1
"""

import json
import os
import uuid
import urllib.error
import urllib.request
from datetime import datetime
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

from resiliencia import CircuitBreaker, CircuitoAbiertoError, ejecutar_con_resiliencia

PUERTO = int(os.environ.get("PORT", "8082"))
URL_TECNICOS = os.environ.get("URL_TECNICOS", "http://127.0.0.1:8081")
TIEMPO_LIMITE = float(os.environ.get("TIMEOUT_TECNICOS", "2.0"))
MAX_REINTENTOS = int(os.environ.get("MAX_REINTENTOS", "2"))

circuit_breaker_tecnicos = CircuitBreaker(umbral_fallos=3, tiempo_recuperacion=15.0)

# Datos en memoria: en E1/E2 base se mantiene almacenamiento temporal hasta E3.
INCIDENCIAS = {
    1: {"id": 1, "titulo": "Sin servicio de internet en el sector sur", "estado": "asignada",
        "tecnico_id": 1, "sla_horas": 8},
    2: {"id": 2, "titulo": "Corte intermitente en el nodo 3", "estado": "en_proceso",
        "tecnico_id": 2, "sla_horas": 4},
    3: {"id": 3, "titulo": "Cambio de router en oficina", "estado": "nueva",
        "tecnico_id": None, "sla_horas": 24},
}


def _llamar_tecnico_http(tecnico_id, correlacion):
    """Realiza una peticion HTTP con timeout explicito hacia servicio-tecnicos."""
    peticion = urllib.request.Request(
        f"{URL_TECNICOS}/api/tecnicos/{tecnico_id}",
        headers={"X-Correlation-Id": correlacion, "Accept": "application/json"},
    )
    with urllib.request.urlopen(peticion, timeout=TIEMPO_LIMITE) as respuesta:
        return json.loads(respuesta.read().decode("utf-8"))


def consultar_tecnico(tecnico_id, correlacion):
    """Consulta el servicio de tecnicos protegido con timeout, reintentos y circuit breaker."""
    return ejecutar_con_resiliencia(
        lambda: _llamar_tecnico_http(tecnico_id, correlacion),
        circuit_breaker_tecnicos,
        max_reintentos=MAX_REINTENTOS,
    )


class Manejador(BaseHTTPRequestHandler):

    def _responder(self, codigo, cuerpo, correlacion):
        datos = json.dumps(cuerpo, ensure_ascii=False).encode("utf-8")
        self.send_response(codigo)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(datos)))
        self.send_header("X-Correlation-Id", correlacion)
        self.end_headers()
        self.wfile.write(datos)

    def do_GET(self):
        correlacion = self.headers.get("X-Correlation-Id") or str(uuid.uuid4())
        print(f"{datetime.now():%Y-%m-%d %H:%M:%S} [{correlacion}] GET {self.path}", flush=True)

        if self.path == "/actuator/health":
            return self._responder(
                200,
                {
                    "status": "UP",
                    "servicio": "servicio-incidencias",
                    "circuit_breaker": circuit_breaker_tecnicos.estado_actual(),
                },
                correlacion,
            )

        if self.path == "/api/incidencias":
            return self._responder(200, list(INCIDENCIAS.values()), correlacion)

        if self.path.startswith("/api/incidencias/"):
            try:
                incidencia_id = int(self.path.rsplit("/", 1)[1])
            except ValueError:
                return self._responder(400, {"error": "el id debe ser un numero"}, correlacion)

            incidencia = INCIDENCIAS.get(incidencia_id)
            if incidencia is None:
                return self._responder(404, {"error": f"la incidencia {incidencia_id} no existe"}, correlacion)

            respuesta = dict(incidencia)
            if incidencia["tecnico_id"] is None:
                respuesta["tecnico"] = None
                respuesta["aviso"] = "sin asignar"
                return self._responder(200, respuesta, correlacion)

            try:
                respuesta["tecnico"] = consultar_tecnico(incidencia["tecnico_id"], correlacion)
            except CircuitoAbiertoError as error:
                return self._responder(
                    503,
                    {
                        "error": "el servicio de tecnicos no esta disponible",
                        "detalle": str(error),
                        "reintentar": True,
                        "incidencia_id": incidencia_id,
                        "circuit_breaker_estado": circuit_breaker_tecnicos.estado_actual()["estado"],
                    },
                    correlacion,
                )
            except urllib.error.HTTPError as error:
                # Si es 5xx agoto reintentos; si es 400/404 se propaga directo.
                codigo = 503 if error.code >= 500 else error.code
                return self._responder(
                    codigo,
                    {
                        "error": "el servicio de tecnicos rechazo o fallo la consulta",
                        "detalle": error.reason,
                        "reintentar": codigo == 503,
                        "incidencia_id": incidencia_id,
                        "circuit_breaker_estado": circuit_breaker_tecnicos.estado_actual()["estado"],
                    },
                    correlacion,
                )
            except (urllib.error.URLError, TimeoutError, OSError) as error:
                # El servicio de tecnicos no responde: se degrada el servicio,
                # no se rompe la consulta de la incidencia.
                return self._responder(
                    503,
                    {
                        "error": "el servicio de tecnicos no esta disponible",
                        "detalle": str(error),
                        "reintentar": True,
                        "incidencia_id": incidencia_id,
                        "circuit_breaker_estado": circuit_breaker_tecnicos.estado_actual()["estado"],
                    },
                    correlacion,
                )

            return self._responder(200, respuesta, correlacion)

        self._responder(404, {"error": "ruta no encontrada"}, correlacion)

    def log_message(self, formato, *args):
        pass


if __name__ == "__main__":
    print(f"servicio-incidencias escuchando en http://localhost:{PUERTO}", flush=True)
    ThreadingHTTPServer(("0.0.0.0", PUERTO), Manejador).serve_forever()
