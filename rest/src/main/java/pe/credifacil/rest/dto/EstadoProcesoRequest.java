package pe.credifacil.rest.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import pe.credifacil.rest.model.EstadoSolicitud;

/** Lo que envía el proceso BPEL al avanzar la solicitud (score y observación son opcionales). */
public record EstadoProcesoRequest(
        @NotNull(message = "es obligatorio") EstadoSolicitud estado,
        @Min(value = 0, message = "debe estar entre 0 y 1000") @Max(value = 1000, message = "debe estar entre 0 y 1000") Integer score,
        @Size(max = 10, message = "admite como máximo 10 caracteres") String nivelRiesgo,
        @Size(max = 500, message = "admite como máximo 500 caracteres") String observacion) { }
