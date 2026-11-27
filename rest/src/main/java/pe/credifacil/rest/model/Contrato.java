package pe.credifacil.rest.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/** Contrato y cronograma de una solicitud aprobada (tablas cre_contrato y cre_contrato_cuota). */
@Entity
@Table(name = "cre_contrato")
public class Contrato {

    public enum Estado { PENDIENTE_FIRMA, FIRMADO }

    @Id
    @Column(name = "V_ID_CONTRATO", length = 20)
    private String idContrato;

    @OneToOne
    @JoinColumn(name = "I_ID_SOLICITUD", nullable = false)
    private Solicitud solicitud;

    @Column(name = "N_TASA_EFECTIVA_ANUAL", nullable = false, precision = 5, scale = 2)
    private BigDecimal tasaEfectivaAnual;

    @Column(name = "N_CUOTA_MENSUAL", nullable = false, precision = 12, scale = 2)
    private BigDecimal cuotaMensual;

    @OneToMany(mappedBy = "contrato", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("numeroCuota")
    private List<CuotaContrato> cuotas = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(name = "V_ESTADO", nullable = false, length = 20)
    private Estado estado = Estado.PENDIENTE_FIRMA;

    @Column(name = "D_FECHA_FIRMA")
    private OffsetDateTime fechaFirma;

    @Column(name = "I_INTENTOS_OTP_FALLIDOS", nullable = false)
    private int intentosOtpFallidos;

    protected Contrato() { }

    public Contrato(String idContrato, Solicitud solicitud, BigDecimal tasaEfectivaAnual, BigDecimal cuotaMensual,
                    List<Cuota> cronograma) {
        this.idContrato = idContrato;
        this.solicitud = solicitud;
        this.tasaEfectivaAnual = tasaEfectivaAnual;
        this.cuotaMensual = cuotaMensual;
        cronograma.forEach(c -> cuotas.add(new CuotaContrato(this, c)));
    }

    public String getIdContrato() { return idContrato; }
    public Solicitud getSolicitud() { return solicitud; }
    public BigDecimal getTasaEfectivaAnual() { return tasaEfectivaAnual; }
    public BigDecimal getCuotaMensual() { return cuotaMensual; }
    public List<Cuota> getCronograma() { return cuotas.stream().map(CuotaContrato::aCuota).toList(); }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
    public OffsetDateTime getFechaFirma() { return fechaFirma; }
    public void setFechaFirma(OffsetDateTime fechaFirma) { this.fechaFirma = fechaFirma; }
    public int getIntentosOtpFallidos() { return intentosOtpFallidos; }
    public void setIntentosOtpFallidos(int intentosOtpFallidos) { this.intentosOtpFallidos = intentosOtpFallidos; }
}
