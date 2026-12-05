package cl.transaccion.listener;

import cl.transaccion.model.TransaccionEvent;
import cl.transaccion.service.TransaccionService;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.*;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class TransaccionKafkaListener {
  private static final Logger log = LoggerFactory.getLogger(TransaccionKafkaListener.class);
  private final JsonMapper mapper;
  private final TransaccionService service;

  public TransaccionKafkaListener(JsonMapper mapper, TransaccionService service) {
    this.mapper = mapper;
    this.service = service;
  }

  @KafkaListener(topics = "banco-transacciones", groupId = "transaccion-worker")
  public void receive(ConsumerRecord<String, String> record) {
    service.consume(mapper.readValue(record.value(), TransaccionEvent.class), true);
    log.info(
        "Kafka consumido topic={} partition={} offset={}",
        record.topic(),
        record.partition(),
        record.offset());
  }

  @KafkaListener(topics = "emailss", groupId = "message-worker")
  public void message(ConsumerRecord<String, String> record) {
    var json = mapper.readTree(record.value());
    if (json == null || !json.hasNonNull("message") || json.get("message").asText().isBlank())
      throw new IllegalArgumentException("Mensaje inválido");
    log.info("Mensaje consumido partition={} offset={}", record.partition(), record.offset());
  }
}
