package cl.transaccion.controller;

import cl.transaccion.dto.TransaccionDto;
import cl.transaccion.model.TransaccionEntity;
import cl.transaccion.repository.TransaccionRepository;
import cl.transaccion.service.TransaccionService;
import jakarta.validation.Valid;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.http.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class TransaccionController {
  private final TransaccionService service;
  private final TransaccionRepository repository;

  public TransaccionController(TransaccionService service, TransaccionRepository repository) {
    this.service = service;
    this.repository = repository;
  }

  @PostMapping({"/transacciones", "/transaccion"})
  public ResponseEntity<?> create(
      @RequestHeader("Idempotency-Key") String key,
      @Valid @RequestBody TransaccionDto dto,
      JwtAuthenticationToken auth) {
    return ResponseEntity.accepted().body(view(service.create(auth.getName(), key, dto)));
  }

  @GetMapping("/transacciones")
  public Map<String, Object> list(
      @RequestParam(defaultValue = "0") int page, JwtAuthenticationToken auth) {
    if (page < 0) throw new IllegalArgumentException("Página negativa");
    var pageable = PageRequest.of(page, 25, Sort.by("createdAt").descending());
    var result =
        admin(auth)
            ? repository.findAll(pageable)
            : repository.findByOwnerId(auth.getName(), pageable);
    return Map.of(
        "items",
        result.map(TransaccionController::view).getContent(),
        "page",
        page,
        "hasNext",
        result.hasNext(),
        "total",
        result.getTotalElements());
  }

  @GetMapping("/transacciones/{id}")
  public Map<String, Object> get(@PathVariable UUID id, JwtAuthenticationToken auth) {
    var entity =
        repository
            .findById(id)
            .filter(t -> admin(auth) || t.getOwnerId().equals(auth.getName()))
            .orElseThrow(
                () ->
                    new ResponseStatusException(HttpStatus.NOT_FOUND, "Transacción no encontrada"));
    return view(entity);
  }

  @GetMapping("/session")
  public Map<String, Object> session(JwtAuthenticationToken auth) {
    return Map.of(
        "subject",
        auth.getName(),
        "roles",
        auth.getAuthorities().stream().map(a -> a.getAuthority()).toList());
  }

  private static boolean admin(JwtAuthenticationToken auth) {
    return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
  }

  static Map<String, Object> view(TransaccionEntity t) {
    var out = new LinkedHashMap<String, Object>();
    out.put("id", t.getId());
    out.put("usuario", t.getUsuario());
    out.put("monto", t.getMonto().toPlainString());
    out.put("origen", t.getOrigen());
    out.put("createdAt", t.getCreatedAt());
    out.put("kafkaPublished", t.isKafkaPublished());
    out.put("rabbitPublished", t.isRabbitPublished());
    out.put("kafkaConsumed", t.isKafkaConsumed());
    out.put("rabbitConsumed", t.isRabbitConsumed());
    out.put("attempts", t.getAttempts());
    out.put("lastError", t.getLastError());
    out.put(
        "status",
        t.isKafkaConsumed() && t.isRabbitConsumed()
            ? "PROCESSED"
            : t.isKafkaPublished() && t.isRabbitPublished() ? "QUEUED" : "PENDING");
    return out;
  }
}
