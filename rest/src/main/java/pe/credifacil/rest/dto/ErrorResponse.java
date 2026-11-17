package pe.credifacil.rest.dto;

import java.time.OffsetDateTime;

/** Formato único de error de la API: código, mensaje y fecha/hora. */
public record ErrorResponse(String codigo, String mensaje, OffsetDateTime timestamp) { }
