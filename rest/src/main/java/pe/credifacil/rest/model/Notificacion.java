package pe.credifacil.rest.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;

/** Notificación enviada (simulada) guardada en la tabla cre_notificacion. */
@Entity
@Table(name = "cre_notificacion")
public class Notificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "I_ID_NOTIFICACION")
    private Long idNotificacion;

    @Column(name = "V_DESTINATARIO", nullable = false, length = 120)
    private String destinatario;

    @Column(name = "V_CANAL", nullable = false, length = 5)
    private String canal;

    @Column(name = "V_PLANTILLA", nullable = false, length = 30)
    private String plantilla;

    @Column(name = "V_DATOS", length = 1000)
    private String datos;

    @Column(name = "V_ESTADO", nullable = false, length = 10)
    private String estado;

    @Column(name = "D_FECHA_ENVIO", nullable = false)
    private OffsetDateTime fechaEnvio;

    protected Notificacion() { }

    public Notificacion(String destinatario, String canal, String plantilla, String datos, String estado,
                        OffsetDateTime fechaEnvio) {
        this.destinatario = destinatario;
        this.canal = canal;
        this.plantilla = plantilla;
        this.datos = datos;
        this.estado = estado;
        this.fechaEnvio = fechaEnvio;
    }

    public Long getIdNotificacion() { return idNotificacion; }
    public String getEstado() { return estado; }
}
