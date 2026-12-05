package cl.transaccion.shared;

import java.time.Instant;
import java.util.Set;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.Jwt;

/** Adaptado del JwtPolicy recibido. Solo access tokens Cognito para clientes permitidos. */
public final class JwtPolicy implements OAuth2TokenValidator<Jwt> {
  private final Set<String> clients;

  public JwtPolicy(Set<String> clients) {
    if (clients.isEmpty()) throw new IllegalArgumentException("Configure COGNITO_CLIENT_IDS");
    this.clients = Set.copyOf(clients);
  }

  @Override
  public OAuth2TokenValidatorResult validate(Jwt jwt) {
    try {
      boolean valid =
          "access".equals(jwt.getClaimAsString("token_use"))
              && clients.contains(jwt.getClaimAsString("client_id"))
              && jwt.getSubject() != null
              && !jwt.getSubject().isBlank()
              && jwt.getExpiresAt() != null
              && jwt.getIssuedAt() != null
              && jwt.getExpiresAt().isAfter(jwt.getIssuedAt())
              && !jwt.getIssuedAt().isAfter(Instant.now().plusSeconds(30));
      if (valid) return OAuth2TokenValidatorResult.success();
    } catch (RuntimeException ignored) {
      /* Claims con tipos incorrectos: rechazar. */
    }
    return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
  }
}
