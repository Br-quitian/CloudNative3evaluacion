package cl.transaccion;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import cl.transaccion.listener.TransaccionRabbitListener;
import cl.transaccion.service.TransaccionService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import tools.jackson.databind.json.JsonMapper;

class RabbitDlqTest {
  @Test
  void malformedMessageIsRejectedWithoutRequeue() {
    var service = mock(TransaccionService.class);
    var listener = new TransaccionRabbitListener(JsonMapper.builder().build(), service);
    assertThrows(
        AmqpRejectAndDontRequeueException.class,
        () ->
            listener.receive(
                new Message("not-json".getBytes(java.nio.charset.StandardCharsets.UTF_8))));
    verifyNoInteractions(service);
  }
}
