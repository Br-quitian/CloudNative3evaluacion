package cl.transaccion.kafkaadmin;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class KafkaAdminTest {
  @Test
  void applicationTopicsCannotBeDeleted() {
    assertThrows(
        ResponseStatusException.class, () -> KafkaAdminController.editable("banco-transacciones"));
  }

  @Test
  void labTopicsCanBeManaged() {
    assertDoesNotThrow(() -> KafkaAdminController.editable("tx.lab.demo"));
  }

  @Test
  void rejectsUnknownConfiguration() {
    assertThrows(
        IllegalArgumentException.class,
        () -> KafkaAdminController.validateConfigs(Map.of("unknown.key", "1")));
  }

  @Test
  void validatesRetentionAndIsr() {
    assertThrows(
        IllegalArgumentException.class,
        () -> KafkaAdminController.validateConfigs(Map.of("min.insync.replicas", "4")));
    assertEquals(
        "60000",
        KafkaAdminController.validateConfigs(Map.of("retention.ms", "60000")).get("retention.ms"));
  }
}
