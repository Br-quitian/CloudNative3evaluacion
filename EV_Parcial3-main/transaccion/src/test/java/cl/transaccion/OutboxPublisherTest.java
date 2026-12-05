package cl.transaccion;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cl.transaccion.dto.TransaccionDto;
import cl.transaccion.model.*;
import cl.transaccion.repository.TransaccionRepository;
import cl.transaccion.service.OutboxPublisher;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import tools.jackson.databind.json.JsonMapper;

class OutboxPublisherTest {
  @Test
  @SuppressWarnings("unchecked")
  void retriesOnlyTransportThatFailed() {
    var repository = mock(TransaccionRepository.class);
    KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
    var rabbit = mock(RabbitTemplate.class);
    var entity =
        new TransaccionEntity(
            "u", "request01", new TransaccionDto("demo", BigDecimal.TEN, Origen.APP));
    when(repository.lock(entity.getId())).thenReturn(Optional.of(entity));
    when(kafka.send(eq("banco-transacciones"), eq("demo"), anyString()))
        .thenReturn(
            CompletableFuture.failedFuture(new IllegalStateException("offline")),
            CompletableFuture.completedFuture(null));
    doAnswer(
            call -> {
              CorrelationData c = call.getArgument(3);
              c.getFuture().complete(new CorrelationData.Confirm(true, null));
              return null;
            })
        .when(rabbit)
        .send(
            eq("tx.events"),
            eq("transaction.created"),
            any(org.springframework.amqp.core.Message.class),
            any(CorrelationData.class));
    var publisher = new OutboxPublisher(repository, kafka, rabbit, JsonMapper.builder().build());
    publisher.publish(entity.getId());
    assertFalse(entity.isKafkaPublished());
    assertTrue(entity.isRabbitPublished());
    assertEquals(1, entity.getAttempts());
    publisher.publish(entity.getId());
    assertTrue(entity.isKafkaPublished());
    assertNull(entity.getLastError());
    verify(rabbit, times(1))
        .send(
            anyString(),
            anyString(),
            any(org.springframework.amqp.core.Message.class),
            any(CorrelationData.class));
  }
}
