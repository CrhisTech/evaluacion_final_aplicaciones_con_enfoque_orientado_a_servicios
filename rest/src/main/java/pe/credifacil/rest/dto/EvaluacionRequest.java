package pe.credifacil.rest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EvaluacionRequest(
        @NotNull(message = "es obligatoria (APROBADA o RECHAZADA)") DecisionAnalista decision,
        @NotBlank(message = "es obligatorio") @Size(max = 500, message = "admite como máximo 500 caracteres") String comentario,
        @NotBlank(message = "es obligatorio") String idAnalista) {

    public enum DecisionAnalista { APROBADA, RECHAZADA }
}
