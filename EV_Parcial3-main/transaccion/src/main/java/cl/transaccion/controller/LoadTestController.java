package cl.transaccion.controller;

import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

@RestController
@RequestMapping("/apit")
public class LoadTestController {

    private static final String TOPIC = "banco-transacciones";
    private static final int MAX_COUNT = 10_000;

    private final KafkaTemplate<String, String> kafkaTemplate;

    private final AtomicBoolean running = new AtomicBoolean(false);

    public LoadTestController(
            KafkaTemplate<String, String> kafkaTemplate) {

        this.kafkaTemplate = kafkaTemplate;
    }

    @PostMapping("/start")
    public Map<String, Object> startLoadTest(
            @RequestParam(defaultValue = "10000") int count) {

        if (count <= 0 || count > MAX_COUNT) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cantidad permitida: 1 a 10000"
            );
        }

        if (!running.compareAndSet(false, true)) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Ya existe una prueba en ejecución"
            );
        }

        try {

            // Preasignar memoria para los resultados.
            List<CompletableFuture<Boolean>> futures =
                    new ArrayList<>(count);

            // Identificador único para cada prueba.
            String testId = UUID.randomUUID().toString();

            // Obtener metadata antes de iniciar la medición.
            kafkaTemplate.partitionsFor(TOPIC);

            long timestamp = System.currentTimeMillis();

            long startTime = System.nanoTime();

            for (int i = 0; i < count; i++) {

                String usuario = "load-" + testId + "-" + i;

                String json = "{\"usuario\":\"" + usuario
                        + "\",\"monto\":" + (10000 + i)
                        + ",\"origen\":\"APP\""
                        + ",\"timestamp\":" + timestamp
                        + "}";

                try {

                    var future = kafkaTemplate
                            .send(TOPIC, usuario, json)
                            .handle((result, error) -> error == null);

                    futures.add(future);

                } catch (RuntimeException ex) {
                    // Detener el envío si ocurre un error inmediato.
                    break;
                }
            }

            long enqueueEnd = System.nanoTime();

            // Esperar todas las confirmaciones simultáneamente.
            CompletableFuture.allOf(
                    futures.toArray(CompletableFuture<?>[]::new)
            ).join();

            long endTime = System.nanoTime();

            long confirmed = futures.stream()
                    .filter(CompletableFuture::join)
                    .count();

            double enqueueMs =
                    (enqueueEnd - startTime) / 1_000_000.0;

            double totalMs =
                    (endTime - startTime) / 1_000_000.0;

            double throughput =
                    confirmed / (totalMs / 1000.0);

            return Map.of(
                    "testId", testId,
                    "topic", TOPIC,
                    "solicitadas", count,
                    "encoladas", futures.size(),
                    "confirmadas", confirmed,
                    "fallidas", count - confirmed,
                    "tiempoEncoladoMs", enqueueMs,
                    "tiempoTotalMs", totalMs,
                    "transaccionesPorSegundo", throughput,
                    "objetivoCumplido",
                        confirmed == count && totalMs < 1000
            );

        } finally {
            running.set(false);
        }
    }
}