package pe.credifacil.rest.dto;

import pe.credifacil.rest.model.Cuota;

import java.math.BigDecimal;
import java.util.List;

public record ContratoResponse(String idContrato, BigDecimal tasaEfectivaAnual, BigDecimal cuotaMensual,
                               List<Cuota> cronograma) { }
