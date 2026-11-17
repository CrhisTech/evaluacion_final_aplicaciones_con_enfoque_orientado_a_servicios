package pe.credifacil.soap.service;

import org.springframework.stereotype.Service;
import pe.credifacil.soap.exception.DatosInvalidosException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Simula el abono interbancario.
 *  - Un CCI que empieza con "000" se trata como cuenta inexistente → RECHAZADO.
 *  - Si el mismo idPrestamo ya se desembolsó, devuelve la misma operación (no paga dos veces).
 */
@Service
public class DesembolsoService {

    public record Operacion(String idOperacion, String estado, OffsetDateTime fechaHora) { }

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final Map<String, Operacion> procesados = new ConcurrentHashMap<>();
    private final AtomicInteger correlativo = new AtomicInteger(0);

    public Operacion registrar(String idPrestamo, String cuentaCCI, BigDecimal monto, String moneda) {
        if (idPrestamo == null || idPrestamo.isBlank()) {
            throw new DatosInvalidosException("El idPrestamo es obligatorio");
        }
        if (!cuentaCCI.matches("\\d{20}")) {
            throw new DatosInvalidosException("La cuenta CCI debe tener 20 dígitos");
        }
        if (!"PEN".equals(moneda)) {
            throw new DatosInvalidosException("Solo se desembolsa en soles (moneda PEN)");
        }
        if (monto.compareTo(new BigDecimal("500")) < 0 || monto.compareTo(new BigDecimal("20000")) > 0) {
            throw new DatosInvalidosException("El monto debe estar entre S/ 500 y S/ 20 000");
        }

        Operacion previa = procesados.get(idPrestamo);
        if (previa != null && "PROCESADO".equals(previa.estado())) {
            return previa;
        }

        OffsetDateTime ahora = OffsetDateTime.now(LIMA).withNano(0);
        String idOperacion = "OP-" + ahora.format(FECHA) + "-" + String.format("%06d", correlativo.incrementAndGet());
        String estado = cuentaCCI.startsWith("000") ? "RECHAZADO" : "PROCESADO";
        Operacion operacion = new Operacion(idOperacion, estado, ahora);
        procesados.put(idPrestamo, operacion);
        return operacion;
    }
}
