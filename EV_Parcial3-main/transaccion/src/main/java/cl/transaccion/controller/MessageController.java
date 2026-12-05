package cl.transaccion.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import org.springframework.http.*;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/messages")
public class MessageController {
  public record Request(@NotBlank @Size(max = 2000) String message) {}

  private final KafkaTemplate<String, String> kafka;
  private final JsonMapper mapper;

  public MessageController(KafkaTemplate<String, String> kafka, JsonMapper mapper) {
    this.kafka = kafka;
    this.mapper = mapper;
  }

  @PostMapping
  public ResponseEntity<?> send(@Valid @RequestBody Request request) {
    try {
      var meta =
          kafka
              .send("emailss", mapper.writeValueAsString(request))
              .get(10, TimeUnit.SECONDS)
              .getRecordMetadata();
      return ResponseEntity.status(201)
          .body(
              Map.of(
                  "topic", meta.topic(), "partition", meta.partition(), "offset", meta.offset()));
    } catch (Exception e) {
      if (e instanceof InterruptedException) Thread.currentThread().interrupt();
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE, "Kafka no confirmó el envío");
    }
  }
}
