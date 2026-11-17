package pe.credifacil.rest.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Cuota(int nroCuota, LocalDate fechaVencimiento, BigDecimal capital, BigDecimal interes, BigDecimal cuota) { }
