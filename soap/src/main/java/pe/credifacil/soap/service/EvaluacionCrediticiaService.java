package pe.credifacil.soap.service;

import org.springframework.stereotype.Service;
import pe.credifacil.soap.exception.DatosInvalidosException;

import java.math.BigDecimal;

/**
 * Calcula el score (0–1000) y la decisión.
 * Reglas (valores de ejemplo que el grupo puede ajustar):
 *  - Se parte de 1000 y se descuenta según la calificación SBS y según qué parte del ingreso
 *    se iría en deudas (cuota del nuevo préstamo + 5 % de la deuda actual).
 *  - Score >= 700 → BAJO; 500–699 → MEDIO; < 500 → ALTO.
 *  - ALTO, DUDOSO o PÉRDIDA → RECHAZAR. MEDIO → REVISAR. BAJO con monto > S/ 5 000 → REVISAR. BAJO → APROBAR.
 */
@Service
public class EvaluacionCrediticiaService {

    public record Resultado(int score, String nivelRiesgo, String decision) { }

    /** Tasa efectiva anual de referencia para estimar la cuota. */
    private static final double TEA_REFERENCIA = 0.35;
    private static final BigDecimal MONTO_MINIMO = new BigDecimal("500");
    private static final BigDecimal MONTO_MAXIMO = new BigDecimal("20000");
    private static final BigDecimal MONTO_REVISION = new BigDecimal("5000");

    public Resultado calcular(BigDecimal ingresoMensual, BigDecimal deudaTotal, String calificacionSBS,
                              BigDecimal monto, int plazoMeses) {
        validar(ingresoMensual, deudaTotal, monto, plazoMeses);

        int score = 1000 - descuentoPorCalificacion(calificacionSBS);

        double cuota = cuotaMensual(monto.doubleValue(), plazoMeses);
        double cargaDeudas = cuota + deudaTotal.doubleValue() * 0.05;
        double ratio = cargaDeudas / ingresoMensual.doubleValue();
        if (ratio > 0.50) {
            score -= 400;
        } else if (ratio > 0.40) {
            score -= 250;
        } else if (ratio > 0.30) {
            score -= 120;
        } else if (ratio > 0.20) {
            score -= 50;
        }
        score = Math.max(0, Math.min(1000, score));

        String nivel = score >= 700 ? "BAJO" : score >= 500 ? "MEDIO" : "ALTO";
        String decision;
        if ("ALTO".equals(nivel) || "DUDOSO".equals(calificacionSBS) || "PERDIDA".equals(calificacionSBS)) {
            decision = "RECHAZAR";
        } else if ("MEDIO".equals(nivel) || monto.compareTo(MONTO_REVISION) > 0) {
            decision = "REVISAR";
        } else {
            decision = "APROBAR";
        }
        return new Resultado(score, nivel, decision);
    }

    private static int descuentoPorCalificacion(String calificacion) {
        return switch (calificacion) {
            case "NORMAL" -> 0;
            case "CPP" -> 200;
            case "DEFICIENTE" -> 400;
            case "DUDOSO" -> 600;
            default -> 800; // PERDIDA
        };
    }

    /** Cuota con el método francés: monto * i / (1 - (1 + i)^-n). */
    static double cuotaMensual(double monto, int plazoMeses) {
        double tem = Math.pow(1 + TEA_REFERENCIA, 1.0 / 12) - 1;
        return monto * tem / (1 - Math.pow(1 + tem, -plazoMeses));
    }

    private static void validar(BigDecimal ingreso, BigDecimal deuda, BigDecimal monto, int plazo) {
        if (ingreso.signum() <= 0) {
            throw new DatosInvalidosException("El ingreso mensual debe ser mayor que 0");
        }
        if (deuda.signum() < 0) {
            throw new DatosInvalidosException("La deuda total no puede ser negativa");
        }
        if (monto.compareTo(MONTO_MINIMO) < 0 || monto.compareTo(MONTO_MAXIMO) > 0) {
            throw new DatosInvalidosException("El monto debe estar entre S/ 500 y S/ 20 000");
        }
        if (plazo < 6 || plazo > 36) {
            throw new DatosInvalidosException("El plazo debe estar entre 6 y 36 meses");
        }
    }
}
