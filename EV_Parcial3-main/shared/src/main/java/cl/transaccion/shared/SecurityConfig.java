package cl.transaccion.shared;

import java.net.URI;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.*;

@Configuration(proxyBeanMethods = false)
public class SecurityConfig {
  @Bean
  JwtDecoder jwtDecoder(
      @Value("${app.security.issuer}") String issuer,
      @Value("${app.security.client-ids}") String clientIds) {
    URI uri = URI.create(issuer);
    if (!"https".equals(uri.getScheme())
        || uri.getHost() == null
        || uri.getQuery() != null
        || uri.getFragment() != null
        || uri.getUserInfo() != null
        || issuer.endsWith("/"))
      throw new IllegalArgumentException("COGNITO_ISSUER debe ser el issuer HTTPS sin barra final");
    var decoder =
        NimbusJwtDecoder.withJwkSetUri(issuer + "/.well-known/jwks.json")
            .jwsAlgorithm(org.springframework.security.oauth2.jose.jws.SignatureAlgorithm.RS256)
            .build();
    var clients = new HashSet<>(Arrays.asList(clientIds.split(",")));
    clients.removeIf(String::isBlank);
    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(
            JwtValidators.createDefaultWithIssuer(issuer), new JwtPolicy(clients)));
    return decoder;
  }

  @Bean
  SecurityFilterChain security(
      HttpSecurity http,
      JwtDecoder decoder,
      @Value("${app.cors.origins:http://localhost:5173}") List<String> origins)
      throws Exception {
    if (origins.isEmpty() || origins.stream().anyMatch(s -> s.contains("*")))
      throw new IllegalArgumentException("Configure orígenes CORS explícitos");
    var cors = new CorsConfiguration();
    cors.setAllowedOrigins(origins);
    cors.setAllowCredentials(false);
    cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "Idempotency-Key"));
    cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    var source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", cors);
    return http.csrf(c -> c.disable())
        .cors(c -> c.configurationSource(source))
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .requestCache(c -> c.disable())
        .formLogin(c -> c.disable())
        .httpBasic(c -> c.disable())
        .authorizeHttpRequests(
            a ->
                a.requestMatchers("/actuator/health", "/actuator/health/**")
                    .permitAll()
                    .requestMatchers("/api/admin/**")
                    .hasRole("ADMIN")
                    .requestMatchers(HttpMethod.GET, "/api/**")
                    .hasAnyRole("ADMIN", "USER", "READER")
                    .requestMatchers(
                        HttpMethod.POST, "/api/transacciones", "/api/transaccion", "/messages")
                    .hasAnyRole("ADMIN", "USER")
                    .anyRequest()
                    .denyAll())
        .oauth2ResourceServer(
            o ->
                o.jwt(
                    j ->
                        j.decoder(decoder)
                            .jwtAuthenticationConverter(
                                jwt -> {
                                  var roles = new ArrayList<SimpleGrantedAuthority>();
                                  var groups = jwt.getClaimAsStringList("cognito:groups");
                                  if (groups != null)
                                    for (String role : List.of("ADMIN", "USER", "READER"))
                                      if (groups.contains("TX_" + role))
                                        roles.add(new SimpleGrantedAuthority("ROLE_" + role));
                                  return new JwtAuthenticationToken(jwt, roles, jwt.getSubject());
                                })))
        .build();
  }
}
