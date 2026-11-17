package pe.credifacil.rest.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SolicitudRequest(
        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "\\d{8}", message = "debe tener 8 dígitos") String dni,
        @NotBlank(message = "es obligatorio") @Size(max = 60, message = "admite como máximo 60 caracteres") String nombres,
        @NotBlank(message = "es obligatorio") @Size(max = 60, message = "admite como máximo 60 caracteres") String apellidos,
        @NotNull(message = "es obligatoria") @Past(message = "debe ser una fecha pasada") LocalDate fechaNacimiento,
        @NotBlank(message = "es obligatorio") @Email(message = "no tiene un formato válido") String email,
        @NotBlank(message = "es obligatorio")
        @Pattern(regexp = "9\\d{8}", message = "debe tener 9 dígitos y empezar con 9") String telefono,
        @NotNull(message = "es obligatorio") @Positive(message = "debe ser mayor que 0") BigDecimal ingresoMensual,
        @NotNull(message = "es obligatorio")
        @DecimalMin(value = "500", message = "debe ser como mínimo S/ 500")
        @DecimalMax(value = "20000", message = "debe ser como máximo S/ 20 000") BigDecimal monto,
        @NotNull(message = "es obligatorio")
        @Min(value = 6, message = "debe ser como mínimo 6 meses")
        @Max(value = 36, message = "debe ser como máximo 36 meses") Integer plazoMeses,
        @NotBlank(message = "es obligatoria")
        @Pattern(regexp = "\\d{20}", message = "debe tener 20 dígitos") String cuentaCCI) { }
