package com.sgiri.comun.resiliencia;

import com.sgiri.comun.web.ProblemException;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Llamada síncrona entre servicios con tiempo límite de 2 s, dos reintentos y
 * disyuntor por destino. Devuelve 503/504 en vez de propagar el fallo crudo.
 */
@Component
public class ResilientClient {

    public static final int TIMEOUT_MS = 2000;
    private static final int RETRIES = 2;

    private final RestClient restClient;
    private final Map<String, CircuitBreaker> breakers = new ConcurrentHashMap<>();

    public ResilientClient(RestClient.Builder builder) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(TIMEOUT_MS);
        factory.setReadTimeout(TIMEOUT_MS);
        this.restClient = builder.requestFactory(factory).build();
    }

    public <T> T get(String service, String url, Class<T> type,
                     String authorization, String correlationId) {
        CircuitBreaker breaker = breakers.computeIfAbsent(service,
                key -> new CircuitBreaker(5, 15_000L));
        if (!breaker.allow()) {
            throw new ProblemException(503, "DEPENDENCY_UNAVAILABLE", "Servicio no disponible",
                    "El disyuntor de " + service + " está abierto.");
        }
        for (int intento = 0; intento <= RETRIES; intento++) {
            try {
                T body = restClient.get()
                        .uri(url)
                        .headers(headers -> {
                            if (authorization != null && !authorization.isBlank()) {
                                headers.set("Authorization", authorization);
                            }
                            if (correlationId != null && !correlationId.isBlank()) {
                                headers.set("X-Correlation-Id", correlationId);
                            }
                        })
                        .retrieve()
                        .body(type);
                breaker.success();
                return body;
            } catch (HttpClientErrorException.NotFound exc) {
                breaker.success();
                throw new ProblemException(404, "RESOURCE_NOT_FOUND", "No encontrado",
                        "El recurso no existe en " + service + ".");
            } catch (HttpClientErrorException exc) {
                breaker.success();
                throw new ProblemException(422, "VALIDATION_ERROR", "Solicitud rechazada",
                        "El servicio " + service + " rechazó la consulta.");
            } catch (HttpServerErrorException | ResourceAccessException exc) {
                breaker.failure();
                if (intento == RETRIES) {
                    throw new ProblemException(503, "DEPENDENCY_UNAVAILABLE", "Servicio no disponible",
                            "No se pudo contactar a " + service + ".");
                }
            } catch (Exception exc) {
                breaker.failure();
                if (intento == RETRIES) {
                    throw new ProblemException(503, "DEPENDENCY_UNAVAILABLE", "Servicio no disponible",
                            "No se pudo contactar a " + service + ".");
                }
            }
        }
        throw new ProblemException(503, "DEPENDENCY_UNAVAILABLE", "Servicio no disponible",
                "No se pudo contactar a " + service + ".");
    }
}
