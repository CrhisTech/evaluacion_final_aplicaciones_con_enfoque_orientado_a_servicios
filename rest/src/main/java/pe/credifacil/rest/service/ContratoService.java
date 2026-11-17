package pe.credifacil.rest.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import pe.credifacil.rest.dto.AceptacionRequest;
import pe.credifacil.rest.dto.AceptacionResponse;
import pe.credifacil.rest.dto.ContratoResponse;
import pe.credifacil.rest.exception.ApiException;
import pe.credifacil.rest.model.Contrato;
import pe.credifacil.rest.model.Cuota;
import pe.credifacil.rest.model.EstadoSolicitud;
import pe.credifacil.rest.model.Solicitud;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Genera el contrato con cronograma (método francés) y registra su aceptación con OTP. */
@Service
public class ContratoService {

    private static final Set<EstadoSolicitud> CON_CONTRATO = EnumSet.of(EstadoSolicitud.APROBADA,
            EstadoSolicitud.CONTRATO_FIRMADO, EstadoSolicitud.DESEMBOLSADA);
    private static final MathContext MC = MathContext.DECIMAL64;

    private final SolicitudService solicitudService;
    private final String otpSimulado;
    private final int intentosMaximos;

    public ContratoService(SolicitudService solicitudService,
                           @Value("${credifacil.otp.simulado}") String otpSimulado,
                           @Value("${credifacil.otp.intentos-maximos}") int intentosMaximos) {
        this.solicitudService = solicitudService;
        this.otpSimulado = otpSimulado;
        this.intentosMaximos = intentosMaximos;
    }

    // ---------- GET /api/solicitudes/{id}/contrato ----------

    public ContratoResponse obtener(Long id) {
        Solicitud s = solicitudService.buscar(id);
        Contrato c = contratoDe(s);
        return new ContratoResponse(c.getIdContrato(), c.getTasaEfectivaAnual(), c.getCuotaMensual(), c.getCronograma());
    }

    // ---------- POST /api/solicitudes/{id}/aceptacion ----------

    public AceptacionResponse aceptar(Long id, AceptacionRequest req) {
        Solicitud s = solicitudService.buscar(id);
        synchronized (s) {
            Contrato c = contratoDe(s);
            if (c.getEstado() == Contrato.Estado.FIRMADO) {
                throw ApiException.conflicto("CONTRATO_YA_FIRMADO", "El contrato " + c.getIdContrato() + " ya fue firmado");
            }
            if (c.getIntentosOtpFallidos() >= intentosMaximos) {
                throw ApiException.conflicto("OTP_BLOQUEADO",
                        "Se superó el máximo de " + intentosMaximos + " intentos de OTP; el contrato quedó bloqueado");
            }
            if (!Boolean.TRUE.equals(req.aceptaTerminos())) {
                throw ApiException.datosInvalidos("TERMINOS_NO_ACEPTADOS", "Debe aceptar los términos del contrato");
            }
            if (!otpSimulado.equals(req.codigoOTP())) {
                c.setIntentosOtpFallidos(c.getIntentosOtpFallidos() + 1);
                int restantes = intentosMaximos - c.getIntentosOtpFallidos();
                throw new ApiException(HttpStatus.BAD_REQUEST, "OTP_INVALIDO",
                        "Código OTP incorrecto; intentos restantes: " + restantes);
            }
            c.setEstado(Contrato.Estado.FIRMADO);
            c.setFechaFirma(SolicitudService.ahora());
            s.setEstado(EstadoSolicitud.CONTRATO_FIRMADO);
            return new AceptacionResponse(c.getIdContrato(), c.getEstado().name(), c.getFechaFirma());
        }
    }

    private Contrato contratoDe(Solicitud s) {
        if (!CON_CONTRATO.contains(s.getEstado())) {
            throw ApiException.conflicto("ESTADO_INVALIDO", "La solicitud " + s.getIdSolicitud()
                    + " no está aprobada (estado actual: " + s.getEstado() + ")");
        }
        synchronized (s) {
            if (s.getContrato() == null) {
                s.setContrato(generar(s));
            }
            return s.getContrato();
        }
    }

    /** TEA según nivel de riesgo (valores de ejemplo). */
    static BigDecimal tea(String nivelRiesgo) {
        return "MEDIO".equals(nivelRiesgo) ? new BigDecimal("39.90") : new BigDecimal("29.90");
    }

    static Contrato generar(Solicitud s) {
        BigDecimal tea = tea(s.getNivelRiesgo());
        int n = s.getPlazoMeses();
        // TEM = (1 + TEA)^(1/12) - 1
        BigDecimal tem = BigDecimal.valueOf(Math.pow(1 + tea.doubleValue() / 100, 1.0 / 12) - 1);
        BigDecimal monto = s.getMonto();
        // Cuota = monto * TEM / (1 - (1 + TEM)^-n)
        BigDecimal factor = BigDecimal.ONE.subtract(BigDecimal.ONE.divide((BigDecimal.ONE.add(tem)).pow(n, MC), MC));
        BigDecimal cuota = monto.multiply(tem, MC).divide(factor, MC).setScale(2, RoundingMode.HALF_UP);

        List<Cuota> cronograma = new ArrayList<>();
        BigDecimal saldo = monto;
        LocalDate primera = SolicitudService.ahora().toLocalDate().plusMonths(1);
        for (int i = 1; i <= n; i++) {
            BigDecimal interes = saldo.multiply(tem, MC).setScale(2, RoundingMode.HALF_UP);
            BigDecimal capital = (i == n) ? saldo : cuota.subtract(interes);
            BigDecimal total = capital.add(interes);
            saldo = saldo.subtract(capital);
            cronograma.add(new Cuota(i, primera.plusMonths(i - 1L), capital, interes, total));
        }
        return new Contrato("CTR-" + s.getIdSolicitud(), tea, cuota, List.copyOf(cronograma));
    }
}
