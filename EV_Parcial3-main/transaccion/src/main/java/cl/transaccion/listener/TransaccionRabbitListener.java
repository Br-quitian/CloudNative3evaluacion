package cl.transaccion.listener;

import cl.transaccion.model.TransaccionEvent;
import cl.transaccion.service.TransaccionService;
import java.nio.charset.StandardCharsets;
import org.slf4j.*;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class TransaccionRabbitListener {
  private static final Logger log = LoggerFactory.getLogger(TransaccionRabbitListener.class);
  private final JsonMapper mapper;
  private final TransaccionService service;

  public TransaccionRabbitListener(JsonMapper mapper, TransaccionService service) {
    this.mapper = mapper;
    this.service = service;
  }

  @RabbitListener(queues = "tx.transactions")
  public void receive(Message message) {
    String id = message.getMessageProperties().getMessageId();
    try {
      service.consume(
          mapper.readValue(
              new String(message.getBody(), StandardCharsets.UTF_8), TransaccionEvent.class),
          false);
      log.info("RabbitMQ consumido id={}", id);
    } catch (Exception e) {
      log.error(
          "RabbitMQ rechazado; enrutamiento DLX a tx.transactions.dlq id={} causa={}",
          id,
          e.getClass().getSimpleName());
      throw new AmqpRejectAndDontRequeueException("Evento no procesado", e);
    }
  }
}
