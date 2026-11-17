package pe.credifacil.rest.dto;

import java.time.OffsetDateTime;

public record EvaluacionResponse(Long idSolicitud, String estado, OffsetDateTime fechaEvaluacion) { }
