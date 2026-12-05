package cl.transaccion;

import static org.junit.jupiter.api.Assertions.*;

import cl.transaccion.dto.TransaccionDto;
import cl.transaccion.model.Origen;
import cl.transaccion.repository.TransaccionRepository;
import cl.transaccion.service.TransaccionService;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.web.server.ResponseStatusException;

@DataJpaTest(
    properties = {"spring.flyway.enabled=false", "spring.jpa.hibernate.ddl-auto=create-drop"})
@Import(TransaccionService.class)
@org.springframework.test.context.ContextConfiguration(
    classes = TransaccionServiceTest.PersistenceConfig.class)
class TransaccionServiceTest {
  @org.springframework.context.annotation.Configuration
  @org.springframework.boot.persistence.autoconfigure.EntityScan(
      basePackageClasses = cl.transaccion.model.TransaccionEntity.class)
  @org.springframework.data.jpa.repository.config.EnableJpaRepositories(
      basePackageClasses = TransaccionRepository.class)
  static class PersistenceConfig {}

  @Autowired TransaccionService service;
  @Autowired TransaccionRepository repository;

  TransaccionDto dto() {
    return new TransaccionDto("demo", new BigDecimal("12000.00"), Origen.APP);
  }

  @Test
  void savesAndReusesSameKey() {
    var a = service.create("u", "request01", dto());
    var b = service.create("u", "request01", dto());
    assertEquals(a.getId(), b.getId());
    assertEquals(1, repository.count());
  }

  @Test
  void rejectsSameKeyDifferentPayload() {
    service.create("u", "request01", dto());
    assertThrows(
        ResponseStatusException.class,
        () ->
            service.create(
                "u", "request01", new TransaccionDto("other", BigDecimal.TEN, Origen.WEB)));
  }

  @Test
  void isolatesKeysByOwner() {
    var a = service.create("a", "request01", dto());
    var b = service.create("b", "request01", dto());
    assertNotEquals(a.getId(), b.getId());
  }

  @Test
  void repeatedConsumptionIsIdempotent() {
    var t = service.create("u", "request01", dto());
    service.consume(t.event(), true);
    service.consume(t.event(), true);
    service.consume(t.event(), false);
    assertTrue(t.isKafkaConsumed());
    assertTrue(t.isRabbitConsumed());
    assertEquals(1, repository.count());
  }

  @Test
  void rejectsForeignEvent() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            service.consume(
                new cl.transaccion.model.TransaccionEvent(
                    java.util.UUID.randomUUID(),
                    "demo",
                    BigDecimal.TEN,
                    Origen.WEB,
                    System.currentTimeMillis()),
                true));
  }
}
