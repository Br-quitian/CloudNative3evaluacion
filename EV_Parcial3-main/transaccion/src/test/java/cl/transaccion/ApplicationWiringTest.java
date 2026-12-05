package cl.transaccion;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import cl.transaccion.repository.TransaccionRepository;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.web.SecurityFilterChain;

@SpringBootTest(
    properties = {
      "spring.datasource.url=jdbc:h2:mem:wiring;DB_CLOSE_DELAY=-1",
      "spring.datasource.username=sa",
      "spring.datasource.password=",
      "spring.jpa.hibernate.ddl-auto=create-drop",
      "spring.flyway.enabled=false",
      "app.security.issuer=https://example.invalid/pool",
      "app.security.client-ids=test-client",
      "spring.kafka.admin.auto-create=false",
      "spring.kafka.admin.fail-fast=false",
      "spring.kafka.listener.auto-startup=false",
      "spring.kafka.streams.auto-startup=false",
      "spring.rabbitmq.listener.simple.auto-startup=false",
      "spring.rabbitmq.password=test-only"
    })
class ApplicationWiringTest {
  @Autowired ApplicationContext context;

  @Test
  void loadsIntegratedApplicationWithoutExternalServices() {
    assertNotNull(context.getBean(TransaccionRepository.class));
    assertNotNull(context.getBean(KafkaTemplate.class));
    assertNotNull(context.getBean(RabbitTemplate.class));
    assertNotNull(context.getBean(SecurityFilterChain.class));
  }
}
