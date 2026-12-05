package cl.transaccion.kafkaadmin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.config.ConfigResource;
import org.slf4j.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/kafka")
public class KafkaAdminController {
  private static final Logger log = LoggerFactory.getLogger(KafkaAdminController.class);
  private final Admin admin;

  public KafkaAdminController(Admin admin) {
    this.admin = admin;
  }

  public record Create(
      @NotBlank String name,
      @Min(1) @Max(48) int partitions,
      @Min(1) @Max(3) short replicationFactor,
      Map<String, String> configs) {}

  public record Update(@Min(1) @Max(48) Integer partitions, Map<String, String> configs) {}

  @GetMapping("/brokers")
  public Object brokers() throws Exception {
    return admin.describeCluster().nodes().get(10, TimeUnit.SECONDS).stream()
        .map(n -> Map.of("id", n.id(), "host", n.host(), "port", n.port()))
        .toList();
  }

  @GetMapping("/topics")
  public Object topics() throws Exception {
    var names = admin.listTopics().names().get(10, TimeUnit.SECONDS);
    var descriptions = admin.describeTopics(names).allTopicNames().get(10, TimeUnit.SECONDS);
    return descriptions.values().stream()
        .sorted(Comparator.comparing(TopicDescription::name))
        .map(
            d ->
                Map.of(
                    "name",
                    d.name(),
                    "partitions",
                    d.partitions().size(),
                    "replicationFactor",
                    d.partitions().isEmpty() ? 0 : d.partitions().getFirst().replicas().size(),
                    "editable",
                    d.name().startsWith("tx.lab.")))
        .toList();
  }

  @GetMapping("/topics/{name}/configs")
  public Object configs(@PathVariable String name) throws Exception {
    readable(name);
    var resource = new ConfigResource(ConfigResource.Type.TOPIC, name);
    var config =
        admin.describeConfigs(List.of(resource)).all().get(10, TimeUnit.SECONDS).get(resource);
    var out = new TreeMap<String, String>();
    for (var entry : config.entries())
      if (!entry.isSensitive() && entry.value() != null) out.put(entry.name(), entry.value());
    return out;
  }

  @PostMapping("/topics")
  @ResponseStatus(HttpStatus.CREATED)
  public Object create(@Valid @RequestBody Create req) throws Exception {
    editable(req.name());
    var configs = validateConfigs(req.configs());
    admin
        .createTopics(
            List.of(
                new NewTopic(req.name(), req.partitions(), req.replicationFactor())
                    .configs(configs)))
        .all()
        .get(10, TimeUnit.SECONDS);
    log.info("Kafka topic creado name={}", req.name());
    return Map.of("name", req.name());
  }

  @PatchMapping("/topics/{name}")
  public Object update(@PathVariable String name, @Valid @RequestBody Update req) throws Exception {
    editable(name);
    var config = validateConfigs(req.configs());
    if (req.partitions() == null && config.isEmpty())
      throw new IllegalArgumentException("Sin cambios");
    int current =
        admin
            .describeTopics(List.of(name))
            .allTopicNames()
            .get(10, TimeUnit.SECONDS)
            .get(name)
            .partitions()
            .size();
    if (req.partitions() != null && req.partitions() < current)
      throw new ResponseStatusException(
          HttpStatus.BAD_REQUEST, "Kafka no permite reducir particiones");
    if (req.partitions() != null && req.partitions() > current)
      admin
          .createPartitions(Map.of(name, NewPartitions.increaseTo(req.partitions())))
          .all()
          .get(10, TimeUnit.SECONDS);
    if (!config.isEmpty()) {
      var resource = new ConfigResource(ConfigResource.Type.TOPIC, name);
      Collection<AlterConfigOp> operations =
          config.entrySet().stream()
              .map(
                  e ->
                      new AlterConfigOp(
                          new ConfigEntry(e.getKey(), e.getValue()), AlterConfigOp.OpType.SET))
              .toList();
      admin.incrementalAlterConfigs(Map.of(resource, operations)).all().get(10, TimeUnit.SECONDS);
    }
    log.info("Kafka topic actualizado name={}", name);
    return Map.of("name", name, "status", "updated");
  }

  @DeleteMapping("/topics/{name}/configs/{key}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void resetConfig(@PathVariable String name, @PathVariable String key) throws Exception {
    editable(name);
    if (!Set.of(
            "cleanup.policy",
            "retention.ms",
            "retention.bytes",
            "segment.ms",
            "segment.bytes",
            "min.insync.replicas")
        .contains(key)) throw new IllegalArgumentException("Configuración no permitida");
    var resource = new ConfigResource(ConfigResource.Type.TOPIC, name);
    Collection<AlterConfigOp> operations =
        List.of(new AlterConfigOp(new ConfigEntry(key, null), AlterConfigOp.OpType.DELETE));
    admin.incrementalAlterConfigs(Map.of(resource, operations)).all().get(10, TimeUnit.SECONDS);
    log.info("Kafka configuración restablecida topic={} key={}", name, key);
  }

  @DeleteMapping("/topics/{name}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void delete(@PathVariable String name) throws Exception {
    editable(name);
    admin.deleteTopics(List.of(name)).all().get(10, TimeUnit.SECONDS);
    log.info("Kafka topic eliminado name={}", name);
  }

  static void readable(String name) {
    if (!name.matches("[A-Za-z0-9._-]{1,200}") || name.equals(".") || name.equals(".."))
      throw new IllegalArgumentException("Nombre inválido");
  }

  static void editable(String name) {
    readable(name);
    if (!name.startsWith("tx.lab."))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Solo se modifican tópicos tx.lab.*");
  }

  static Map<String, String> validateConfigs(Map<String, String> values) {
    if (values == null) return Map.of();
    for (var entry : values.entrySet()) {
      String k = entry.getKey(), v = entry.getValue();
      if (v == null) throw new IllegalArgumentException("Valor vacío");
      switch (k) {
        case "cleanup.policy" -> {
          if (!Set.of("delete", "compact", "compact,delete").contains(v))
            throw new IllegalArgumentException("cleanup.policy inválida");
        }
        case "retention.ms",
            "retention.bytes",
            "segment.ms",
            "segment.bytes",
            "min.insync.replicas" -> {
          long n = Long.parseLong(v);
          if (n < 1 || (k.equals("min.insync.replicas") && n > 3))
            throw new IllegalArgumentException("Valor fuera de rango");
        }
        default -> throw new IllegalArgumentException("Configuración no permitida");
      }
    }
    return Map.copyOf(values);
  }

  @ExceptionHandler({
    java.util.concurrent.ExecutionException.class,
    java.util.concurrent.TimeoutException.class
  })
  public ResponseEntity<?> brokerError(Exception error) {
    Throwable cause = error.getCause() == null ? error : error.getCause();
    log.warn("Kafka admin falló: {}", cause.getClass().getSimpleName());
    int status =
        cause instanceof org.apache.kafka.common.errors.TopicExistsException
            ? 409
            : cause instanceof org.apache.kafka.common.errors.UnknownTopicOrPartitionException
                ? 404
                : 503;
    return ResponseEntity.status(status)
        .body(
            Map.of(
                "detail",
                status == 409
                    ? "El tópico ya existe"
                    : status == 404
                        ? "El tópico no existe"
                        : "Kafka no confirmó la operación; consulta el estado antes de repetir"));
  }
}
