package cl.transaccion.rabbitadmin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

/** API propia sobre RabbitMQ Management; credenciales siempre del lado servidor. */
@RestController
@RequestMapping("/api/admin/rabbit")
public class RabbitAdminController {
  private static final Logger log = LoggerFactory.getLogger(RabbitAdminController.class);
  private final HttpClient client =
      HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(5))
          .followRedirects(HttpClient.Redirect.NEVER)
          .build();
  private final String base, auth, vhost;
  private final JsonMapper mapper;

  public RabbitAdminController(
      @Value("${app.rabbit.management-url}") String base,
      @Value("${app.rabbit.user}") String user,
      @Value("${app.rabbit.password}") String password,
      @Value("${app.rabbit.vhost:/}") String vhost,
      JsonMapper mapper) {
    this.base = base.replaceAll("/$", "");
    this.vhost = vhost;
    this.mapper = mapper;
    this.auth =
        "Basic "
            + Base64.getEncoder()
                .encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8));
  }

  public record QueueRequest(@NotBlank String name) {}

  public record ExchangeRequest(
      @NotBlank String name, @Pattern(regexp = "direct|topic|fanout") @NotNull String type) {}

  public record BindingRequest(
      @NotBlank String exchange,
      @NotBlank String queue,
      @NotNull @Size(max = 200) String routingKey) {}

  @GetMapping("/resources")
  public Map<String, Object> resources() {
    return Map.of(
        "queues",
        call("GET", path("queues", vhost), null),
        "exchanges",
        call("GET", path("exchanges", vhost), null),
        "bindings",
        call("GET", path("bindings", vhost), null));
  }

  @PostMapping("/queues")
  @ResponseStatus(HttpStatus.CREATED)
  public Object createQueue(@Valid @RequestBody QueueRequest req) {
    editable(req.name());
    call(
        "PUT",
        path("queues", vhost, req.name()),
        Map.of(
            "durable", true, "auto_delete", false, "arguments", Map.of("x-queue-type", "quorum")));
    log.info("Rabbit cola creada name={}", req.name());
    return Map.of("name", req.name());
  }

  @DeleteMapping("/queues/{name}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteQueue(@PathVariable String name) {
    editable(name);
    call("DELETE", path("queues", vhost, name), null);
    log.info("Rabbit cola eliminada name={}", name);
  }

  @PostMapping("/exchanges")
  @ResponseStatus(HttpStatus.CREATED)
  public Object createExchange(@Valid @RequestBody ExchangeRequest req) {
    editable(req.name());
    call(
        "PUT",
        path("exchanges", vhost, req.name()),
        Map.of(
            "type",
            req.type(),
            "durable",
            true,
            "auto_delete",
            false,
            "internal",
            false,
            "arguments",
            Map.of()));
    log.info("Rabbit exchange creado name={}", req.name());
    return Map.of("name", req.name());
  }

  @DeleteMapping("/exchanges/{name}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteExchange(@PathVariable String name) {
    editable(name);
    call("DELETE", path("exchanges", vhost, name), null);
    log.info("Rabbit exchange eliminado name={}", name);
  }

  @PostMapping("/bindings")
  @ResponseStatus(HttpStatus.CREATED)
  public Object createBinding(@Valid @RequestBody BindingRequest req) {
    editable(req.exchange());
    editable(req.queue());
    call(
        "POST",
        path("bindings", vhost, "e", req.exchange(), "q", req.queue()),
        Map.of("routing_key", req.routingKey(), "arguments", Map.of()));
    log.info("Rabbit binding creado exchange={} queue={}", req.exchange(), req.queue());
    return Map.of("status", "created");
  }

  @DeleteMapping("/bindings")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  public void deleteBinding(
      @RequestParam String exchange,
      @RequestParam String queue,
      @RequestParam String propertiesKey) {
    editable(exchange);
    editable(queue);
    if (propertiesKey == null || propertiesKey.length() > 512)
      throw new IllegalArgumentException("Binding inválido");
    call("DELETE", path("bindings", vhost, "e", exchange, "q", queue, propertiesKey), null);
    log.info("Rabbit binding eliminado exchange={} queue={}", exchange, queue);
  }

  public static void editable(String name) {
    if (!name.matches("tx\\.lab\\.[A-Za-z0-9_-][A-Za-z0-9._-]{0,100}"))
      throw new ResponseStatusException(
          HttpStatus.FORBIDDEN, "Solo se modifican recursos tx.lab.*");
  }

  private String path(String... parts) {
    return "/api/"
        + Arrays.stream(parts)
            .map(p -> java.net.URLEncoder.encode(p, StandardCharsets.UTF_8).replace("+", "%20"))
            .collect(java.util.stream.Collectors.joining("/"));
  }

  private Object call(String method, String path, Object body) {
    try {
      var request =
          HttpRequest.newBuilder(URI.create(base + path))
              .timeout(Duration.ofSeconds(10))
              .header("Authorization", auth)
              .header("Content-Type", "application/json")
              .method(
                  method,
                  body == null
                      ? HttpRequest.BodyPublishers.noBody()
                      : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
              .build();
      var response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() < 200 || response.statusCode() >= 300) {
        int status = response.statusCode() == 404 ? 404 : response.statusCode() == 400 ? 400 : 502;
        throw new ResponseStatusException(
            HttpStatusCode.valueOf(status),
            "RabbitMQ rechazó la operación (" + response.statusCode() + ")");
      }
      return response.body().isBlank() ? Map.of() : mapper.readValue(response.body(), Object.class);
    } catch (ResponseStatusException e) {
      throw e;
    } catch (Exception e) {
      if (e instanceof InterruptedException) Thread.currentThread().interrupt();
      log.warn("Rabbit admin no disponible: {}", e.getClass().getSimpleName());
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE,
          "RabbitMQ no confirmó la operación; consulta el estado antes de repetir");
    }
  }
}
