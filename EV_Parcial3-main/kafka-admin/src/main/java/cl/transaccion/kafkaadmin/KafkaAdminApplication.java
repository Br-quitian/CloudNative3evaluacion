package cl.transaccion.kafkaadmin;

import cl.transaccion.shared.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({SecurityConfig.class, ApiErrors.class})
public class KafkaAdminApplication {
  public static void main(String[] args) {
    SpringApplication.run(KafkaAdminApplication.class, args);
  }
}
