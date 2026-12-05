package cl.transaccion.controller;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@org.springframework.core.annotation.Order(-1)
@RestControllerAdvice
public class PersistenceErrors {
  @ExceptionHandler(DataIntegrityViolationException.class)
  ResponseEntity<ProblemDetail> conflict() {
    return ResponseEntity.status(409)
        .body(
            ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "Conflicto de persistencia; si repetiste una solicitud concurrente, consulta y"
                    + " reintenta con la misma Idempotency-Key"));
  }
}
