package cl.transaccion;

import static org.junit.jupiter.api.Assertions.*;

import cl.transaccion.config.PipelineTipology;
import java.util.Properties;
import org.apache.kafka.common.serialization.*;
import org.apache.kafka.streams.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class PipelineTest {
  TopologyTestDriver driver() {
    var builder = new StreamsBuilder();
    new PipelineTipology().pipeline(builder, JsonMapper.builder().build());
    var p = new Properties();
    p.put("application.id", "test-pipeline");
    p.put("bootstrap.servers", "unused:9092");
    return new TopologyTestDriver(builder.build(), p);
  }

  @Test
  void invalidJsonGoesToDlt() {
    try (var d = driver()) {
      var input =
          d.createInputTopic("banco-transacciones", new StringSerializer(), new StringSerializer());
      input.pipeInput("u", "not-json");
      var output =
          d.createOutputTopic(
              "banco-transacciones.DLT", new StringDeserializer(), new StringDeserializer());
      assertEquals("not-json", output.readValue());
    }
  }

  @Test
  void largeAmountProducesAlert() {
    try (var d = driver()) {
      var input =
          d.createInputTopic("banco-transacciones", new StringSerializer(), new StringSerializer());
      input.pipeInput(
          "u",
          "{\"id\":\"10000000-0000-0000-0000-000000000001\",\"usuario\":\"u\",\"monto\":12000,\"origen\":\"APP\",\"timestamp\":123456789}");
      var output =
          d.createOutputTopic("banco-alertas", new StringDeserializer(), new StringDeserializer());
      assertTrue(output.readValue().contains("ALTA"));
    }
  }

  @Test
  void missingAmountGoesToDltInsteadOfNullPointer() {
    try (var d = driver()) {
      var input =
          d.createInputTopic("banco-transacciones", new StringSerializer(), new StringSerializer());
      input.pipeInput("u", "{\"usuario\":\"u\"}");
      var output =
          d.createOutputTopic(
              "banco-transacciones.DLT", new StringDeserializer(), new StringDeserializer());
      assertFalse(output.isEmpty());
    }
  }
}
