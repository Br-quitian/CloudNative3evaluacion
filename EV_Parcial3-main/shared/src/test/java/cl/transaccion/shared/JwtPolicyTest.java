package cl.transaccion.shared;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.*;

class JwtPolicyTest {
  private Jwt token(String use, String client) {
    return Jwt.withTokenValue("test")
        .header("alg", "RS256")
        .subject("user-1")
        .issuedAt(Instant.now())
        .expiresAt(Instant.now().plusSeconds(300))
        .claim("token_use", use)
        .claim("client_id", client)
        .build();
  }

  @Test
  void acceptsAccessTokenForAllowedClient() {
    assertFalse(new JwtPolicy(Set.of("client")).validate(token("access", "client")).hasErrors());
  }

  @Test
  void rejectsIdToken() {
    assertTrue(new JwtPolicy(Set.of("client")).validate(token("id", "client")).hasErrors());
  }

  @Test
  void rejectsDifferentClient() {
    assertTrue(new JwtPolicy(Set.of("client")).validate(token("access", "other")).hasErrors());
  }

  @Test
  void requiresSubjectAndExpiry() {
    var token =
        Jwt.withTokenValue("t")
            .header("alg", "RS256")
            .claim("token_use", "access")
            .claim("client_id", "client")
            .build();
    assertTrue(new JwtPolicy(Set.of("client")).validate(token).hasErrors());
  }

  @Test
  void defaultValidatorRejectsExpiredAndWrongIssuer() {
    var token =
        Jwt.withTokenValue("t")
            .header("alg", "RS256")
            .subject("u")
            .issuer("https://wrong.example")
            .issuedAt(Instant.now().minusSeconds(900))
            .expiresAt(Instant.now().minusSeconds(600))
            .build();
    assertTrue(
        JwtValidators.createDefaultWithIssuer("https://issuer.example")
            .validate(token)
            .hasErrors());
  }

  @Test
  void verifiesSignatureAndRejectsOtherKey() throws Exception {
    var gen = new com.nimbusds.jose.jwk.gen.RSAKeyGenerator(2048);
    var key = gen.keyID("test").generate();
    var decoder = NimbusJwtDecoder.withPublicKey(key.toRSAPublicKey()).build();
    var claims =
        new com.nimbusds.jwt.JWTClaimsSet.Builder()
            .subject("user")
            .issueTime(new Date())
            .expirationTime(Date.from(Instant.now().plusSeconds(300)))
            .build();
    var jwt =
        new com.nimbusds.jwt.SignedJWT(
            new com.nimbusds.jose.JWSHeader(com.nimbusds.jose.JWSAlgorithm.RS256), claims);
    jwt.sign(new com.nimbusds.jose.crypto.RSASSASigner(key));
    assertEquals("user", decoder.decode(jwt.serialize()).getSubject());
    var other = new com.nimbusds.jose.jwk.gen.RSAKeyGenerator(2048).generate();
    var tampered =
        new com.nimbusds.jwt.SignedJWT(
            new com.nimbusds.jose.JWSHeader(com.nimbusds.jose.JWSAlgorithm.RS256), claims);
    tampered.sign(new com.nimbusds.jose.crypto.RSASSASigner(other));
    assertThrows(JwtException.class, () -> decoder.decode(tampered.serialize()));
  }
}
