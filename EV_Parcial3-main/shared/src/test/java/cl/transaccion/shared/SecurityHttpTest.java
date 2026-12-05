package cl.transaccion.shared;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;

@SpringBootTest(
    classes = SecurityHttpTest.TestApp.class,
    properties = {
      "app.security.issuer=https://example.invalid/pool",
      "app.security.client-ids=client"
    })
@AutoConfigureMockMvc
class SecurityHttpTest {
  @Configuration
  @EnableAutoConfiguration
  @Import({SecurityConfig.class, Endpoints.class})
  static class TestApp {}

  @RestController
  static class Endpoints {
    @GetMapping("/api/session")
    String get() {
      return "ok";
    }

    @PostMapping("/api/transacciones")
    String post() {
      return "ok";
    }

    @GetMapping("/api/admin/test")
    String admin() {
      return "ok";
    }
  }

  @Autowired MockMvc mvc;
  @MockitoBean JwtDecoder decoder;

  void token(String role) {
    when(decoder.decode("valid"))
        .thenReturn(
            Jwt.withTokenValue("valid")
                .header("alg", "RS256")
                .subject("u")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .claim("cognito:groups", List.of("TX_" + role))
                .build());
  }

  @Test
  void anonymousIs401() throws Exception {
    mvc.perform(get("/api/session")).andExpect(status().isUnauthorized());
  }

  @Test
  void invalidTokenIs401() throws Exception {
    when(decoder.decode("bad")).thenThrow(new BadJwtException("invalid"));
    mvc.perform(get("/api/session").header("Authorization", "Bearer bad"))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void readerCanRead() throws Exception {
    token("READER");
    mvc.perform(get("/api/session").header("Authorization", "Bearer valid"))
        .andExpect(status().isOk());
  }

  @Test
  void readerCannotWrite() throws Exception {
    token("READER");
    mvc.perform(post("/api/transacciones").header("Authorization", "Bearer valid"))
        .andExpect(status().isForbidden());
  }

  @Test
  void userCanWrite() throws Exception {
    token("USER");
    mvc.perform(post("/api/transacciones").header("Authorization", "Bearer valid"))
        .andExpect(status().isOk());
  }

  @Test
  void userCannotAdmin() throws Exception {
    token("USER");
    mvc.perform(get("/api/admin/test").header("Authorization", "Bearer valid"))
        .andExpect(status().isForbidden());
  }

  @Test
  void adminCanAdmin() throws Exception {
    token("ADMIN");
    mvc.perform(get("/api/admin/test").header("Authorization", "Bearer valid"))
        .andExpect(status().isOk());
  }

  @Test
  void rejectsForeignCorsOrigin() throws Exception {
    mvc.perform(
            options("/api/session")
                .header("Origin", "https://wrong.example")
                .header("Access-Control-Request-Method", "GET"))
        .andExpect(status().isForbidden());
  }
}
