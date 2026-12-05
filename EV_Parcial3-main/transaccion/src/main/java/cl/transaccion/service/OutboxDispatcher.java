package cl.transaccion.service;

import cl.transaccion.repository.TransaccionRepository;
import java.time.Instant;
import org.slf4j.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.*;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
public class OutboxDispatcher {
  private static final Logger log = LoggerFactory.getLogger(OutboxDispatcher.class);
  private final TransaccionRepository repository;
  private final OutboxPublisher publisher;

  public OutboxDispatcher(TransaccionRepository repository, OutboxPublisher publisher) {
    this.repository = repository;
    this.publisher = publisher;
  }

  @Scheduled(fixedDelayString = "${app.outbox.delay-ms:2000}")
  public void dispatch() {
    for (var id : repository.pending(Instant.now(), PageRequest.of(0, 20))) {
      try {
        publisher.publish(id);
      } catch (Exception e) {
        log.error("Outbox pendiente id={} causa={}", id, e.getClass().getSimpleName());
      }
    }
  }
}
