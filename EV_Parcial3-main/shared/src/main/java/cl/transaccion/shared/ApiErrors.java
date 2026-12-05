package cl.transaccion.shared;

import org.slf4j.*;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrors {
  private static final Logger log = LoggerFactory.getLogger(ApiErrors.class);

  @ExceptionHandler({
    IllegalArgumentException.class,
    MethodArgumentNotValidException.class,
    org.springframework.http.converter.HttpMessageNotReadableException.class,
    org.springframework.web.bind.ServletRequestBindingException.class,
    org.springframework.beans.TypeMismatchException.class
  })
  ResponseEntity<ProblemDetail> badRequest(Exception e) {
    return problem(400, "Solicitud inválida: revisa los campos y formatos");
  }

  @ExceptionHandler(ResponseStatusException.class)
  ResponseEntity<ProblemDetail> status(ResponseStatusException e) {
    return problem(
        e.getStatusCode().value(), e.getReason() == null ? "Solicitud rechazada" : e.getReason());
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<ProblemDetail> failure(Exception e) {
    log.error("Fallo interno: {}", e.getClass().getSimpleName());
    return problem(500, "Error interno. Consulta los logs del servicio");
  }

  private ResponseEntity<ProblemDetail> problem(int code, String message) {
    var body = ProblemDetail.forStatusAndDetail(HttpStatusCode.valueOf(code), message);
    return ResponseEntity.status(code).body(body);
  }
}
