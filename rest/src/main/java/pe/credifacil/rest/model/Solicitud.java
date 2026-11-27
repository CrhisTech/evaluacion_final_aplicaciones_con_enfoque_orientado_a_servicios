package pe.credifacil.rest.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Solicitud de préstamo (tabla cre_solicitud). */
@Entity
@Table(name = "cre_solicitud")
public class Solicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "I_ID_SOLICITUD")
    private Long idSolicitud;

    @Column(name = "C_DNI", nullable = false, length = 8)
    private String dni;

    @Column(name = "V_NOMBRES", nullable = false, length = 60)
    private String nombres;

    @Column(name = "V_APELLIDOS", nullable = false, length = 60)
    private String apellidos;

    @Column(name = "D_FECHA_NACIMIENTO", nullable = false)
    private LocalDate fechaNacimiento;

    @Column(name = "V_EMAIL", nullable = false, length = 120)
    private String email;

    @Column(name = "C_TELEFONO", nullable = false, length = 9)
    private String telefono;

    @Column(name = "N_INGRESO_MENSUAL", nullable = false, precision = 12, scale = 2)
    private BigDecimal ingresoMensual;

    @Column(name = "N_MONTO", nullable = false, precision = 12, scale = 2)
    private BigDecimal monto;

    @Column(name = "I_PLAZO_MESES", nullable = false)
    private Integer plazoMeses;

    @Column(name = "C_CUENTA_CCI", nullable = false, length = 20)
    private String cuentaCCI;

    @Enumerated(EnumType.STRING)
    @Column(name = "V_ESTADO", nullable = false, length = 20)
    private EstadoSolicitud estado;

    @Column(name = "D_FECHA_REGISTRO", nullable = false)
    private OffsetDateTime fechaRegistro;

    @Column(name = "I_SCORE")
    private Integer score;

    @Column(name = "V_NIVEL_RIESGO", length = 10)
    private String nivelRiesgo;

    @Column(name = "V_OBSERVACION", length = 500)
    private String observacion;

    @Column(name = "V_ID_ANALISTA", length = 20)
    private String idAnalista;

    @Column(name = "D_FECHA_EVALUACION")
    private OffsetDateTime fechaEvaluacion;

    @OneToOne(mappedBy = "solicitud", cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    private Contrato contrato;

    public String nombreCompleto() {
        return nombres + " " + apellidos;
    }

    public Long getIdSolicitud() { return idSolicitud; }
    public void setIdSolicitud(Long idSolicitud) { this.idSolicitud = idSolicitud; }
    public String getDni() { return dni; }
    public void setDni(String dni) { this.dni = dni; }
    public String getNombres() { return nombres; }
    public void setNombres(String nombres) { this.nombres = nombres; }
    public String getApellidos() { return apellidos; }
    public void setApellidos(String apellidos) { this.apellidos = apellidos; }
    public LocalDate getFechaNacimiento() { return fechaNacimiento; }
    public void setFechaNacimiento(LocalDate fechaNacimiento) { this.fechaNacimiento = fechaNacimiento; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public BigDecimal getIngresoMensual() { return ingresoMensual; }
    public void setIngresoMensual(BigDecimal ingresoMensual) { this.ingresoMensual = ingresoMensual; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    public Integer getPlazoMeses() { return plazoMeses; }
    public void setPlazoMeses(Integer plazoMeses) { this.plazoMeses = plazoMeses; }
    public String getCuentaCCI() { return cuentaCCI; }
    public void setCuentaCCI(String cuentaCCI) { this.cuentaCCI = cuentaCCI; }
    public EstadoSolicitud getEstado() { return estado; }
    public void setEstado(EstadoSolicitud estado) { this.estado = estado; }
    public OffsetDateTime getFechaRegistro() { return fechaRegistro; }
    public void setFechaRegistro(OffsetDateTime fechaRegistro) { this.fechaRegistro = fechaRegistro; }
    public Integer getScore() { return score; }
    public void setScore(Integer score) { this.score = score; }
    public String getNivelRiesgo() { return nivelRiesgo; }
    public void setNivelRiesgo(String nivelRiesgo) { this.nivelRiesgo = nivelRiesgo; }
    public String getObservacion() { return observacion; }
    public void setObservacion(String observacion) { this.observacion = observacion; }
    public String getIdAnalista() { return idAnalista; }
    public void setIdAnalista(String idAnalista) { this.idAnalista = idAnalista; }
    public OffsetDateTime getFechaEvaluacion() { return fechaEvaluacion; }
    public void setFechaEvaluacion(OffsetDateTime fechaEvaluacion) { this.fechaEvaluacion = fechaEvaluacion; }
    public Contrato getContrato() { return contrato; }
    public void setContrato(Contrato contrato) { this.contrato = contrato; }
}
