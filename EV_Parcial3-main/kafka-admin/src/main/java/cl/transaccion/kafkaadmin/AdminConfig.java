package cl.transaccion.kafkaadmin;

import java.util.Map;
import org.apache.kafka.clients.admin.Admin;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;

@Configuration(proxyBeanMethods = false)
public class AdminConfig {
  @Bean(destroyMethod = "close")
  Admin kafkaAdminClient(@Value("${spring.kafka.bootstrap-servers}") String servers) {
    return Admin.create(
        Map.of(
            "bootstrap.servers",
            servers,
            "request.timeout.ms",
            5000,
            "default.api.timeout.ms",
            10000));
  }
}
