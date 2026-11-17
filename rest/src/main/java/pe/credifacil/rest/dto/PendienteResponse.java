package pe.credifacil.rest.dto;

import java.math.BigDecimal;

public record PendienteResponse(Long idSolicitud, String solicitante, BigDecimal monto, Integer score,
                                String nivelRiesgo) { }
