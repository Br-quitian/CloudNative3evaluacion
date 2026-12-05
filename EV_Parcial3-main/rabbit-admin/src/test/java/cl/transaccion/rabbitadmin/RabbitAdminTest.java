package cl.transaccion.rabbitadmin;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class RabbitAdminTest {
  @Test
  void protectsApplicationQueues() {
    assertThrows(
        ResponseStatusException.class, () -> RabbitAdminController.editable("tx.transactions"));
  }

  @Test
  void acceptsLabNames() {
    assertDoesNotThrow(() -> RabbitAdminController.editable("tx.lab.demo"));
  }

  @Test
  void rejectsPathInjection() {
    assertThrows(
        ResponseStatusException.class, () -> RabbitAdminController.editable("tx.lab.a/../b"));
  }
}
