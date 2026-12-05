package cl.transaccion.service;

import cl.transaccion.repository.TransaccionRepository;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.*;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class OutboxPublisher {
  private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);
  private final TransaccionRepository repository;
  private final KafkaTemplate<String, String> kafka;
  private final RabbitTemplate rabbit;
  private final JsonMapper mapper;

  public OutboxPublisher(
      TransaccionRepository repository,
      KafkaTemplate<String, String> kafka,
      RabbitTemplate rabbit,
      JsonMapper mapper) {
    this.repository = repository;
    this.kafka = kafka;
    this.rabbit = rabbit;
    this.mapper = mapper;
  }

  @Transactional
  public void publish(UUID id) {
    var t = repository.lock(id).orElseThrow();
    String body = mapper.writeValueAsString(t.event());
    boolean failure = false;
    if (!t.isKafkaPublished())
      try {
        kafka.send("banco-transacciones", t.getUsuario(), body).get(10, TimeUnit.SECONDS);
        t.published(true);
      } catch (Exception e) {
        failure = true;
        t.failed("KAFKA_PUBLISH_PENDING");
        log.warn("Publicación Kafka pendiente id={} causa={}", id, e.getClass().getSimpleName());
        if (e instanceof InterruptedException) Thread.currentThread().interrupt();
      }
    if (!t.isRabbitPublished())
      try {
        var properties = new MessageProperties();
        properties.setContentType("application/json");
        properties.setMessageId(id.toString());
        properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        var correlation = new CorrelationData(UUID.randomUUID().toString());
        rabbit.send(
            "tx.events",
            "transaction.created",
            new Message(body.getBytes(StandardCharsets.UTF_8), properties),
            correlation);
        var confirm = correlation.getFuture().get(10, TimeUnit.SECONDS);
        if (!confirm.isAck() || correlation.getReturned() != null)
          throw new IllegalStateException("RabbitMQ no confirmó el enrutamiento");
        t.published(false);
      } catch (Exception e) {
        failure = true;
        t.failed("RABBIT_PUBLISH_PENDING");
        log.warn("Publicación Rabbit pendiente id={} causa={}", id, e.getClass().getSimpleName());
        if (e instanceof InterruptedException) Thread.currentThread().interrupt();
      }
    if (!failure) t.delivered();
  }
}
