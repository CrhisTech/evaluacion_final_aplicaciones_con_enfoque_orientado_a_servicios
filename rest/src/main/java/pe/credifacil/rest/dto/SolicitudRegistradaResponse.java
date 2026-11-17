package pe.credifacil.rest.dto;

import java.time.OffsetDateTime;

public record SolicitudRegistradaResponse(Long idSolicitud, String estado, OffsetDateTime fechaRegistro) { }
