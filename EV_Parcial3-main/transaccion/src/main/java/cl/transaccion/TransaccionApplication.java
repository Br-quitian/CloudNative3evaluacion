package cl.transaccion;

import cl.transaccion.shared.*;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({SecurityConfig.class, ApiErrors.class})
public class TransaccionApplication {
  public static void main(String[] args) {
    SpringApplication.run(TransaccionApplication.class, args);
  }
}
