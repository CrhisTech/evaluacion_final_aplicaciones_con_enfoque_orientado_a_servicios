package pe.credifacil.rest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record AceptacionRequest(
        @NotNull(message = "es obligatorio") Boolean aceptaTerminos,
        @NotBlank(message = "es obligatorio") @Pattern(regexp = "\\d{6}", message = "debe tener 6 dígitos") String codigoOTP) { }
