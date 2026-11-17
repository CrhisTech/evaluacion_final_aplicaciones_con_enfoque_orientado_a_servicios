package pe.credifacil.rest.dto;

import java.time.OffsetDateTime;

public record AceptacionResponse(String idContrato, String estado, OffsetDateTime fechaFirma) { }
