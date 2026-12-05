package cl.transaccion.service;

import cl.transaccion.dto.TransaccionDto;
import cl.transaccion.model.*;
import cl.transaccion.repository.TransaccionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TransaccionService {
  private final TransaccionRepository repository;

  public TransaccionService(TransaccionRepository repository) {
    this.repository = repository;
  }

  @Transactional
  public TransaccionEntity create(String owner, String key, TransaccionDto dto) {
    if (key == null || !key.matches("[A-Za-z0-9_-]{8,100}"))
      throw new IllegalArgumentException("Idempotency-Key inválida");
    var previous = repository.findByOwnerIdAndRequestKey(owner, key);
    if (previous.isPresent()) {
      if (!previous.get().same(dto))
        throw new ResponseStatusException(HttpStatus.CONFLICT, "Clave utilizada con otros datos");
      return previous.get();
    }
    return repository.saveAndFlush(new TransaccionEntity(owner, key, dto));
  }

  @Transactional
  public void consume(TransaccionEvent event, boolean kafka) {
    if (event == null || !event.valid()) throw new IllegalArgumentException("Evento inválido");
    var entity =
        repository
            .lock(event.id())
            .orElseThrow(() -> new IllegalArgumentException("Transacción desconocida"));
    if (!entity.same(new TransaccionDto(event.usuario(), event.monto(), event.origen())))
      throw new IllegalArgumentException("Evento inconsistente");
    entity.consumed(kafka); // Idempotente: una reentrega no ejecuta un segundo movimiento.
  }
}
