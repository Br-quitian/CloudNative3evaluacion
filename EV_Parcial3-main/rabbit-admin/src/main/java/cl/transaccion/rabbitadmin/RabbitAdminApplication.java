package cl.transaccion.rabbitadmin;

import cl.transaccion.shared.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({SecurityConfig.class, ApiErrors.class})
public class RabbitAdminApplication {
  public static void main(String[] args) {
    SpringApplication.run(RabbitAdminApplication.class, args);
  }
}
