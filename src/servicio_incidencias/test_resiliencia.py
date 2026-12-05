"""Pruebas unitarias para verificar timeout, reintentos y circuit breaker."""

import io
import unittest
import urllib.error

from resiliencia import CircuitBreaker, CircuitoAbiertoError, ejecutar_con_resiliencia


class RelojSimulado:
    def __init__(self, inicio=0.0):
        self.ahora = inicio

    def __call__(self):
        return self.ahora

    def avanzar(self, segundos):
        self.ahora += segundos


class TestResiliencia(unittest.TestCase):
    def test_reintenta_ante_fallo_transitorio_y_recupera(self):
        cb = CircuitBreaker(umbral_fallos=3, tiempo_recuperacion=15.0)
        intentos = {"n": 0}
        esperas = []

        def llamada():
            intentos["n"] += 1
            if intentos["n"] < 3:
                raise TimeoutError("timeout simulado")
            return {"id": 1, "nombre": "Luis Vera"}

        resultado = ejecutar_con_resiliencia(
            llamada, cb, max_reintentos=2, espera_base=0.1, esperar=esperas.append
        )

        self.assertEqual(resultado["nombre"], "Luis Vera")
        self.assertEqual(intentos["n"], 3)
        self.assertEqual(esperas, [0.1, 0.2])
        self.assertEqual(cb.estado_actual()["estado"], CircuitBreaker.CERRADO)

    def test_abre_circuit_breaker_tras_umbral_y_falla_rapido(self):
        reloj = RelojSimulado()
        cb = CircuitBreaker(umbral_fallos=2, tiempo_recuperacion=10.0, reloj=reloj)
        llamadas = {"n": 0}

        def siempre_falla():
            llamadas["n"] += 1
            raise urllib.error.URLError("conexion rechazada")

        for _ in range(2):
            with self.assertRaises(urllib.error.URLError):
                ejecutar_con_resiliencia(
                    siempre_falla, cb, max_reintentos=1, espera_base=0.05, esperar=lambda _: None
                )

        self.assertEqual(cb.estado_actual()["estado"], CircuitBreaker.ABIERTO)
        llamadas_antes = llamadas["n"]

        with self.assertRaises(CircuitoAbiertoError):
            ejecutar_con_resiliencia(siempre_falla, cb, max_reintentos=1, esperar=lambda _: None)

        # Con el circuito abierto no debe invocar la dependencia remota.
        self.assertEqual(llamadas["n"], llamadas_antes)

    def test_transiciona_a_semi_abierto_y_cierra_al_recuperarse(self):
        reloj = RelojSimulado()
        cb = CircuitBreaker(umbral_fallos=1, tiempo_recuperacion=10.0, reloj=reloj)

        with self.assertRaises(TimeoutError):
            ejecutar_con_resiliencia(
                lambda: (_ for _ in ()).throw(TimeoutError("timeout")),
                cb,
                max_reintentos=0,
                esperar=lambda _: None,
            )

        self.assertEqual(cb.estado_actual()["estado"], CircuitBreaker.ABIERTO)

        reloj.avanzar(10.0)
        self.assertEqual(cb.estado_actual()["estado"], CircuitBreaker.SEMI_ABIERTO)

        respuesta = ejecutar_con_resiliencia(
            lambda: {"ok": True}, cb, max_reintentos=0, esperar=lambda _: None
        )
        self.assertEqual(respuesta, {"ok": True})
        self.assertEqual(cb.estado_actual()["estado"], CircuitBreaker.CERRADO)

    def test_no_reintenta_ni_abre_circuito_en_404(self):
        cb = CircuitBreaker(umbral_fallos=1, tiempo_recuperacion=10.0)
        intentos = {"n": 0}

        def not_found():
            intentos["n"] += 1
            raise urllib.error.HTTPError(
                url="http://localhost:8081/api/tecnicos/99",
                code=404,
                msg="Not Found",
                hdrs={},
                fp=io.BytesIO(b""),
            )

        with self.assertRaises(urllib.error.HTTPError):
            ejecutar_con_resiliencia(not_found, cb, max_reintentos=2, esperar=lambda _: None)

        self.assertEqual(intentos["n"], 1)
        self.assertEqual(cb.estado_actual()["estado"], CircuitBreaker.CERRADO)


if __name__ == "__main__":
    unittest.main()
