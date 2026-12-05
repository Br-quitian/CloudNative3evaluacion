package cl.transaccion.config;

import java.util.*;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.util.backoff.FixedBackOff;

@Configuration(proxyBeanMethods = false)
public class KafkaConfig {
  private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);

  @Bean
  org.springframework.kafka.core.KafkaAdmin.NewTopics topics(
      @Value("${app.kafka.replicas:3}") int replicas) {
    return new org.springframework.kafka.core.KafkaAdmin.NewTopics(
        java.util.stream.Stream.of(
                "banco-transacciones",
                "banco-transacciones.DLT",
                "banco-alertas",
                "emailss",
                "emailss.DLT")
            .map(
                n ->
                    TopicBuilder.name(n)
                        .partitions(3)
                        .replicas(replicas)
                        .config("min.insync.replicas", replicas > 1 ? "2" : "1")
                        .build())
            .toArray(NewTopic[]::new));
  }

  @Bean
  DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, String> template) {
    var recoverer =
        new DeadLetterPublishingRecoverer(
            template, (record, error) -> new TopicPartition(record.topic() + ".DLT", -1));
    recoverer.setFailIfSendResultIsError(true);
    return new DefaultErrorHandler(
        (record, error) -> {
          recoverer.accept(record, error);
          log.error(
              "Kafka enviado a DLT topic={} partition={} offset={} causa={}",
              record.topic(),
              record.partition(),
              record.offset(),
              error.getClass().getSimpleName());
        },
        new FixedBackOff(1000L, 3L));
  }
}
