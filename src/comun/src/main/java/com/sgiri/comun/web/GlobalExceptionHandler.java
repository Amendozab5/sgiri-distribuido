package com.sgiri.comun.web;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ProblemException.class)
    public ResponseEntity<Problem> problem(ProblemException exc, HttpServletRequest request) {
        return ResponseEntity.status(exc.getStatus())
                .body(build(request, exc.getStatus(), exc.getCode(), exc.getTitle(), exc.getMessage(), null));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Problem> validation(MethodArgumentNotValidException exc, HttpServletRequest request) {
        List<Problem.Violation> errors = exc.getBindingResult().getFieldErrors().stream()
                .map(this::violation)
                .toList();
        return ResponseEntity.status(400)
                .body(build(request, 400, "VALIDATION_ERROR", "Solicitud inválida",
                        "Uno o más campos no cumplen el contrato.", errors));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Problem> unexpected(Exception exc, HttpServletRequest request) {
        log.error("error no controlado", exc);
        return ResponseEntity.status(500)
                .body(build(request, 500, "INTERNAL_ERROR", "Error interno",
                        "No se pudo completar la operación.", null));
    }

    private Problem.Violation violation(FieldError error) {
        return new Problem.Violation(error.getField(), error.getDefaultMessage());
    }

    private Problem build(HttpServletRequest request, int status, String code, String title,
                          String detail, List<Problem.Violation> errors) {
        Object cid = request.getAttribute("correlationId");
        String correlationId = cid == null ? "" : cid.toString();
        return new Problem(
                "https://errors.sgiri.example/" + code.toLowerCase(),
                title,
                status,
                detail,
                request.getRequestURI(),
                code,
                correlationId,
                errors);
    }
}
