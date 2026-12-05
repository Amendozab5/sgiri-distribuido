"""
Modulo de resiliencia para llamadas HTTP sincronas entre microservicios.

Implementa:
1. Timeout explicito por intento.
2. Reintentos con espera exponencial ante fallos transitorios (red o 5xx).
3. Circuit Breaker con estados CERRADO, ABIERTO y SEMI_ABIERTO.
"""

import threading
import time
import urllib.error


class CircuitoAbiertoError(Exception):
    """Se lanza cuando el circuit breaker esta abierto y bloquea la llamada."""


class CircuitBreaker:
    """Circuit breaker thread-safe con umbral de fallos y recuperacion."""

    CERRADO = "CERRADO"
    ABIERTO = "ABIERTO"
    SEMI_ABIERTO = "SEMI_ABIERTO"

    def __init__(self, umbral_fallos=3, tiempo_recuperacion=15.0, reloj=time.monotonic):
        self.umbral_fallos = umbral_fallos
        self.tiempo_recuperacion = tiempo_recuperacion
        self._reloj = reloj
        self._lock = threading.Lock()
        self._estado = self.CERRADO
        self._fallos_consecutivos = 0
        self._abierto_desde = None

    def estado_actual(self):
        """Devuelve un resumen del estado actual del circuito."""
        with self._lock:
            self._actualizar_si_expiro()
            return {
                "estado": self._estado,
                "fallos_consecutivos": self._fallos_consecutivos,
                "umbral_fallos": self.umbral_fallos,
                "tiempo_recuperacion_s": self.tiempo_recuperacion,
            }

    def _actualizar_si_expiro(self):
        if self._estado == self.ABIERTO and self._abierto_desde is not None:
            if (self._reloj() - self._abierto_desde) >= self.tiempo_recuperacion:
                self._estado = self.SEMI_ABIERTO

    def permitir_llamada(self):
        """Verifica si el circuito permite intentar la peticion."""
        with self._lock:
            self._actualizar_si_expiro()
            if self._estado == self.ABIERTO:
                raise CircuitoAbiertoError(
                    "circuit breaker abierto: el servicio dependiente esta aislado temporalmente"
                )

    def registrar_exito(self):
        """Restablece el circuito al estado CERRADO tras una llamada exitosa."""
        with self._lock:
            self._estado = self.CERRADO
            self._fallos_consecutivos = 0
            self._abierto_desde = None

    def registrar_fallo(self):
        """Incrementa el contador de fallos y abre el circuito si alcanza el umbral."""
        with self._lock:
            self._fallos_consecutivos += 1
            if self._estado == self.SEMI_ABIERTO or self._fallos_consecutivos >= self.umbral_fallos:
                self._estado = self.ABIERTO
                self._abierto_desde = self._reloj()


def _es_error_transitorio(error):
    """Determina si el fallo amerita reintento (errores de red, timeout o HTTP 5xx)."""
    if isinstance(error, urllib.error.HTTPError):
        return error.code in (500, 502, 503, 504)
    return isinstance(error, (urllib.error.URLError, TimeoutError, OSError))


def ejecutar_con_resiliencia(
    funcion_llamada,
    circuit_breaker,
    max_reintentos=2,
    espera_base=0.2,
    esperar=time.sleep,
):
    """
    Ejecuta una llamada remota protegida por circuit breaker y reintentos.

    - Si el circuito esta ABIERTO, falla rapido lanzando CircuitoAbiertoError.
    - Reintenta hasta max_reintentos veces con backoff exponencial solo ante
      errores transitorios (red, timeout o HTTP 502/503/504).
    - Errores de negocio (como HTTP 400 o 404) se propagan sin reintentar y sin
      abrir el circuito.
    """
    circuit_breaker.permitir_llamada()

    ultimo_error = None
    for intento in range(max_reintentos + 1):
        try:
            resultado = funcion_llamada()
            circuit_breaker.registrar_exito()
            return resultado
        except Exception as error:
            if not _es_error_transitorio(error):
                # Un 400 o 404 indica respuesta valida del proveedor, no indisponibilidad.
                circuit_breaker.registrar_exito()
                raise

            ultimo_error = error
            if intento < max_reintentos:
                esperar(espera_base * (2 ** intento))

    circuit_breaker.registrar_fallo()
    raise ultimo_error
