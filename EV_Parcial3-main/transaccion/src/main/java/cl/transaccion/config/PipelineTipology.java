package cl.transaccion.config;

import cl.transaccion.model.TransaccionEvent;
import java.math.BigDecimal;
import java.util.Map;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.StreamsBuilder;
import org.apache.kafka.streams.kstream.*;
import org.slf4j.*;
import org.springframework.context.annotation.*;
import org.springframework.kafka.annotation.EnableKafkaStreams;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableKafkaStreams
public class PipelineTipology {
  private static final Logger log = LoggerFactory.getLogger(PipelineTipology.class);

  record Parsed(String raw, TransaccionEvent event) {}

  @Bean
  public KStream<String, String> pipeline(StreamsBuilder builder, JsonMapper mapper) {
    KStream<String, String> source =
        builder.stream("banco-transacciones", Consumed.with(Serdes.String(), Serdes.String()));
    var parsed =
        source.mapValues(
            raw -> {
              try {
                var event = mapper.readValue(raw, TransaccionEvent.class);
                return new Parsed(raw, event != null && event.valid() ? event : null);
              } catch (RuntimeException e) {
                return new Parsed(raw, null);
              }
            });
    parsed
        .filter((k, v) -> v.event() == null)
        .peek(
            (k, v) -> log.warn("Kafka Streams: evento inválido enviado a banco-transacciones.DLT"))
        .mapValues(v -> v.raw() == null ? "null" : v.raw())
        .to("banco-transacciones.DLT", Produced.with(Serdes.String(), Serdes.String()));
    parsed
        .filter(
            (k, v) -> v.event() != null && v.event().monto().compareTo(new BigDecimal("10000")) > 0)
        .mapValues(
            v ->
                mapper.writeValueAsString(
                    Map.of(
                        "id",
                        v.event().id(),
                        "usuario",
                        v.event().usuario(),
                        "monto",
                        v.event().monto(),
                        "severidad",
                        "ALTA",
                        "motivo",
                        "Monto mayor que 10000")))
        .peek((k, v) -> log.info("Alerta Kafka Streams generada"))
        .to("banco-alertas", Produced.with(Serdes.String(), Serdes.String()));
    return source;
  }
}
