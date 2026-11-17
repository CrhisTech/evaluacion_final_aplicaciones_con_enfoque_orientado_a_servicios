package pe.credifacil.rest.dto;

import java.math.BigDecimal;

public record SolicitudResponse(Long idSolicitud, String estado, BigDecimal monto, Integer plazoMeses,
                                Integer score, String observacion) { }
