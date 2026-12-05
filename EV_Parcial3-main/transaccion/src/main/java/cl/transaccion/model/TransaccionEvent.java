package cl.transaccion.model;

import java.math.BigDecimal;
import java.util.UUID;

public record TransaccionEvent(
    UUID id, String usuario, BigDecimal monto, Origen origen, long timestamp) {
  public boolean valid() {
    return id != null
        && usuario != null
        && !usuario.isBlank()
        && usuario.length() <= 100
        && monto != null
        && monto.signum() > 0
        && monto.compareTo(new BigDecimal("999999999999.99")) <= 0
        && monto.stripTrailingZeros().scale() <= 2
        && origen != null
        && timestamp > 0;
  }
}
