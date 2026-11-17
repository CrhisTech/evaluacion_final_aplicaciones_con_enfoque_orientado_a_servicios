package pe.credifacil.rest.service;

import org.springframework.stereotype.Service;
import pe.credifacil.rest.dto.*;
import pe.credifacil.rest.exception.ApiException;
import pe.credifacil.rest.model.EstadoSolicitud;
import pe.credifacil.rest.model.Solicitud;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Guarda las solicitudes en memoria (se pierden al reiniciar).
 * Al arrancar carga 3 solicitudes de ejemplo para poder probar la bandeja del analista y el contrato,
 * porque el paso de evaluación automática lo hará el proceso BPEL.
 */
@Service
public class SolicitudService {

    static final ZoneId LIMA = ZoneId.of("America/Lima");

    /** Estados en los que una persona ya tiene una solicitud en curso. */
    private static final Set<EstadoSolicitud> EN_CURSO = EnumSet.of(EstadoSolicitud.REGISTRADA,
            EstadoSolicitud.EN_EVALUACION, EstadoSolicitud.EN_REVISION, EstadoSolicitud.APROBADA,
            EstadoSolicitud.CONTRATO_FIRMADO);

    private final Map<Long, Solicitud> solicitudes = new ConcurrentHashMap<>();
    private final AtomicLong secuencia = new AtomicLong(1000);

    public SolicitudService() {
        cargarEjemplos();
    }

    // ---------- POST /api/solicitudes ----------

    public SolicitudRegistradaResponse registrar(SolicitudRequest req) {
        if (Period.between(req.fechaNacimiento(), LocalDate.now(LIMA)).getYears() < 18) {
            throw ApiException.datosInvalidos("DATOS_INVALIDOS", "El solicitante debe ser mayor de edad");
        }
        boolean tieneOtra = solicitudes.values().stream()
                .anyMatch(s -> s.getDni().equals(req.dni()) && EN_CURSO.contains(s.getEstado()));
        if (tieneOtra) {
            throw ApiException.conflicto("SOLICITUD_DUPLICADA",
                    "El DNI " + req.dni() + " ya tiene una solicitud en curso");
        }

        Solicitud s = new Solicitud();
        s.setIdSolicitud(secuencia.incrementAndGet());
        s.setDni(req.dni());
        s.setNombres(req.nombres().trim());
        s.setApellidos(req.apellidos().trim());
        s.setFechaNacimiento(req.fechaNacimiento());
        s.setEmail(req.email().trim());
        s.setTelefono(req.telefono());
        s.setIngresoMensual(req.ingresoMensual());
        s.setMonto(req.monto());
        s.setPlazoMeses(req.plazoMeses());
        s.setCuentaCCI(req.cuentaCCI());
        s.setEstado(EstadoSolicitud.REGISTRADA);
        s.setFechaRegistro(ahora());
        solicitudes.put(s.getIdSolicitud(), s);

        return new SolicitudRegistradaResponse(s.getIdSolicitud(), s.getEstado().name(), s.getFechaRegistro());
    }

    // ---------- GET /api/solicitudes/{id} ----------

    public SolicitudResponse consultar(Long id) {
        Solicitud s = buscar(id);
        return new SolicitudResponse(s.getIdSolicitud(), s.getEstado().name(), s.getMonto(), s.getPlazoMeses(),
                s.getScore(), s.getObservacion());
    }

    // ---------- GET /api/evaluaciones/pendientes ----------

    public List<PendienteResponse> pendientes(int page, int size) {
        return solicitudes.values().stream()
                .filter(s -> s.getEstado() == EstadoSolicitud.EN_REVISION)
                .sorted(Comparator.comparing(Solicitud::getIdSolicitud))
                .skip((long) page * size)
                .limit(size)
                .map(s -> new PendienteResponse(s.getIdSolicitud(), s.nombreCompleto(), s.getMonto(),
                        s.getScore(), s.getNivelRiesgo()))
                .toList();
    }

    public long totalPendientes() {
        return solicitudes.values().stream().filter(s -> s.getEstado() == EstadoSolicitud.EN_REVISION).count();
    }

    // ---------- PUT /api/solicitudes/{id}/evaluacion ----------

    public EvaluacionResponse evaluar(Long id, EvaluacionRequest req) {
        Solicitud s = buscar(id);
        synchronized (s) {
            if (s.getEstado() != EstadoSolicitud.EN_REVISION) {
                throw ApiException.conflicto("ESTADO_INVALIDO",
                        "La solicitud " + id + " no está en revisión (estado actual: " + s.getEstado() + ")");
            }
            s.setEstado(req.decision() == EvaluacionRequest.DecisionAnalista.APROBADA
                    ? EstadoSolicitud.APROBADA : EstadoSolicitud.RECHAZADA);
            s.setObservacion(req.comentario().trim());
            s.setIdAnalista(req.idAnalista().trim());
            s.setFechaEvaluacion(ahora());
        }
        return new EvaluacionResponse(s.getIdSolicitud(), s.getEstado().name(), s.getFechaEvaluacion());
    }

    public Solicitud buscar(Long id) {
        Solicitud s = solicitudes.get(id);
        if (s == null) {
            throw ApiException.noEncontrada(id);
        }
        return s;
    }

    static OffsetDateTime ahora() {
        return OffsetDateTime.now(LIMA).withNano(0);
    }

    // ---------- Datos de ejemplo ----------

    private void cargarEjemplos() {
        ejemplo("71234567", "María Elena", "López Torres", LocalDate.of(1995, 11, 2), "maria.lopez@correo.pe",
                "987654321", "4200", "6000", 24, "00219300123456789012", 620, "MEDIO",
                EstadoSolicitud.EN_REVISION, "Riesgo medio: requiere revisión del analista");
        ejemplo("45678912", "Juan Carlos", "Pérez García", LocalDate.of(1990, 5, 14), "juan.perez@correo.pe",
                "912345678", "3500", "8000", 24, "00211012345678901234", 780, "BAJO",
                EstadoSolicitud.EN_REVISION, "Monto mayor a S/ 5 000: requiere revisión del analista");
        ejemplo("47896541", "Ana Lucía", "Quispe Mamani", LocalDate.of(1992, 7, 8), "ana.quispe@correo.pe",
                "945612378", "2800", "3000", 12, "00305500987654321098", 950, "BAJO",
                EstadoSolicitud.APROBADA, "Aprobación automática");
    }

    private void ejemplo(String dni, String nombres, String apellidos, LocalDate nacimiento, String email,
                         String telefono, String ingreso, String monto, int plazo, String cci, int score,
                         String nivel, EstadoSolicitud estado, String observacion) {
        Solicitud s = new Solicitud();
        s.setIdSolicitud(secuencia.incrementAndGet());
        s.setDni(dni);
        s.setNombres(nombres);
        s.setApellidos(apellidos);
        s.setFechaNacimiento(nacimiento);
        s.setEmail(email);
        s.setTelefono(telefono);
        s.setIngresoMensual(new BigDecimal(ingreso));
        s.setMonto(new BigDecimal(monto));
        s.setPlazoMeses(plazo);
        s.setCuentaCCI(cci);
        s.setFechaRegistro(ahora());
        s.setScore(score);
        s.setNivelRiesgo(nivel);
        s.setEstado(estado);
        s.setObservacion(observacion);
        solicitudes.put(s.getIdSolicitud(), s);
    }
}
