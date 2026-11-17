package pe.credifacil.rest.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

/** Contrato y cronograma de una solicitud aprobada. */
public class Contrato {

    public enum Estado { PENDIENTE_FIRMA, FIRMADO }

    private final String idContrato;
    private final BigDecimal tasaEfectivaAnual;
    private final BigDecimal cuotaMensual;
    private final List<Cuota> cronograma;
    private Estado estado = Estado.PENDIENTE_FIRMA;
    private OffsetDateTime fechaFirma;
    private int intentosOtpFallidos;

    public Contrato(String idContrato, BigDecimal tasaEfectivaAnual, BigDecimal cuotaMensual, List<Cuota> cronograma) {
        this.idContrato = idContrato;
        this.tasaEfectivaAnual = tasaEfectivaAnual;
        this.cuotaMensual = cuotaMensual;
        this.cronograma = cronograma;
    }

    public String getIdContrato() { return idContrato; }
    public BigDecimal getTasaEfectivaAnual() { return tasaEfectivaAnual; }
    public BigDecimal getCuotaMensual() { return cuotaMensual; }
    public List<Cuota> getCronograma() { return cronograma; }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
    public OffsetDateTime getFechaFirma() { return fechaFirma; }
    public void setFechaFirma(OffsetDateTime fechaFirma) { this.fechaFirma = fechaFirma; }
    public int getIntentosOtpFallidos() { return intentosOtpFallidos; }
    public void setIntentosOtpFallidos(int intentosOtpFallidos) { this.intentosOtpFallidos = intentosOtpFallidos; }
}
