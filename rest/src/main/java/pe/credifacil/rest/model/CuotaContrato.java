package pe.credifacil.rest.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Una cuota del cronograma guardada en la tabla cre_contrato_cuota. */
@Entity
@Table(name = "cre_contrato_cuota")
public class CuotaContrato {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "I_ID_CUOTA")
    private Long idCuota;

    @ManyToOne
    @JoinColumn(name = "V_ID_CONTRATO", nullable = false)
    private Contrato contrato;

    @Column(name = "I_NUMERO_CUOTA", nullable = false)
    private int numeroCuota;

    @Column(name = "D_FECHA_VENCIMIENTO", nullable = false)
    private LocalDate fechaVencimiento;

    @Column(name = "N_CAPITAL", nullable = false, precision = 12, scale = 2)
    private BigDecimal capital;

    @Column(name = "N_INTERES", nullable = false, precision = 12, scale = 2)
    private BigDecimal interes;

    @Column(name = "N_CUOTA", nullable = false, precision = 12, scale = 2)
    private BigDecimal cuota;

    protected CuotaContrato() { }

    CuotaContrato(Contrato contrato, Cuota c) {
        this.contrato = contrato;
        this.numeroCuota = c.nroCuota();
        this.fechaVencimiento = c.fechaVencimiento();
        this.capital = c.capital();
        this.interes = c.interes();
        this.cuota = c.cuota();
    }

    Cuota aCuota() {
        return new Cuota(numeroCuota, fechaVencimiento, capital, interes, cuota);
    }
}
