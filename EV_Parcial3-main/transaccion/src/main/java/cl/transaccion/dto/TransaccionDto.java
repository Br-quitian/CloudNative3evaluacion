package cl.transaccion.dto;

import cl.transaccion.model.Origen;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record TransaccionDto(
    @NotBlank @Size(max = 100) String usuario,
    @NotNull @DecimalMin("0.01") @DecimalMax("999999999999.99") @Digits(integer = 12, fraction = 2)
        BigDecimal monto,
    @NotNull Origen origen) {}
