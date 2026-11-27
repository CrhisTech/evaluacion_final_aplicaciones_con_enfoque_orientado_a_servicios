package pe.credifacil.rest.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import pe.credifacil.rest.bpel.ProcesoBpelClient;
import pe.credifacil.rest.dto.*;
import pe.credifacil.rest.exception.ApiException;
import pe.credifacil.rest.model.EstadoSolicitud;
import pe.credifacil.rest.model.Solicitud;
import pe.credifacil.rest.repository.SolicitudRepository;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Solicitudes guardadas en la base de datos H2 (tabla cre_solicitud).
 * Al registrar una solicitud se inicia el proceso BPEL, que hace la evaluación automática
 * y va actualizando el estado con PUT /api/solicitudes/{id}/estado.
 * Los datos de ejemplo (1001, 1002 y 1003) los carga data.sql.
 */
@Service
public class SolicitudService {

    static final ZoneId LIMA = ZoneId.of("America/Lima");

    /** Estados en los que una persona ya tiene una solicitud en curso. */
    private static final Set<EstadoSolicitud> EN_CURSO = EnumSet.of(EstadoSolicitud.REGISTRADA,
            EstadoSolicitud.EN_EVALUACION, EstadoSolicitud.EN_REVISION, EstadoSolicitud.APROBADA,
            EstadoSolicitud.CONTRATO_FIRMADO);

    private final SolicitudRepository repositorio;
    private final ProcesoBpelClient procesoBpel;

    public SolicitudService(SolicitudRepository repositorio, ProcesoBpelClient procesoBpel) {
        this.repositorio = repositorio;
        this.procesoBpel = procesoBpel;
    }

    // ---------- POST /api/solicitudes ----------

    public SolicitudRegistradaResponse registrar(SolicitudRequest req) {
        if (Period.between(req.fechaNacimiento(), LocalDate.now(LIMA)).getYears() < 18) {
            throw ApiException.datosInvalidos("DATOS_INVALIDOS", "El solicitante debe ser mayor de edad");
        }
        if (repositorio.existsByDniAndEstadoIn(req.dni(), EN_CURSO)) {
            throw ApiException.conflicto("SOLICITUD_DUPLICADA",
                    "El DNI " + req.dni() + " ya tiene una solicitud en curso");
        }

        Solicitud s = new Solicitud();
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
        s = repositorio.save(s);

        // Inicia el proceso BPEL; responde EN_EVALUACION y sigue la evaluación por su cuenta
        String estadoProceso = procesoBpel.iniciarSolicitud(s);
        String estado = estadoProceso != null ? estadoProceso : s.getEstado().name();
        return new SolicitudRegistradaResponse(s.getIdSolicitud(), estado, s.getFechaRegistro());
    }

    // ---------- GET /api/solicitudes/{id} ----------

    public SolicitudResponse consultar(Long id) {
        Solicitud s = buscar(id);
        return new SolicitudResponse(s.getIdSolicitud(), s.getEstado().name(), s.getMonto(), s.getPlazoMeses(),
                s.getScore(), s.getObservacion());
    }

    // ---------- GET /api/evaluaciones/pendientes ----------

    public List<PendienteResponse> pendientes(int page, int size) {
        return repositorio.findByEstadoOrderByIdSolicitud(EstadoSolicitud.EN_REVISION, PageRequest.of(page, size)).stream()
                .map(s -> new PendienteResponse(s.getIdSolicitud(), s.nombreCompleto(), s.getMonto(),
                        s.getScore(), s.getNivelRiesgo()))
                .toList();
    }

    public long totalPendientes() {
        return repositorio.countByEstado(EstadoSolicitud.EN_REVISION);
    }

    // ---------- PUT /api/solicitudes/{id}/evaluacion ----------

    public EvaluacionResponse evaluar(Long id, EvaluacionRequest req) {
        Solicitud s = buscar(id);
        if (s.getEstado() != EstadoSolicitud.EN_REVISION) {
            throw ApiException.conflicto("ESTADO_INVALIDO",
                    "La solicitud " + id + " no está en revisión (estado actual: " + s.getEstado() + ")");
        }
        s.setEstado(req.decision() == EvaluacionRequest.DecisionAnalista.APROBADA
                ? EstadoSolicitud.APROBADA : EstadoSolicitud.RECHAZADA);
        s.setObservacion(req.comentario().trim());
        s.setIdAnalista(req.idAnalista().trim());
        s.setFechaEvaluacion(ahora());
        s = repositorio.save(s);

        // Despierta a la instancia BPEL que está esperando la decisión (correlación por idSolicitud)
        procesoBpel.registrarDecisionAnalista(s.getIdSolicitud(), req.decision().name(), s.getObservacion(),
                s.getIdAnalista());
        return new EvaluacionResponse(s.getIdSolicitud(), s.getEstado().name(), s.getFechaEvaluacion());
    }

    // ---------- PUT /api/solicitudes/{id}/estado (lo llama el proceso BPEL) ----------

    public EstadoProcesoResponse actualizarDesdeProceso(Long id, EstadoProcesoRequest req) {
        Solicitud s = buscar(id);
        s.setEstado(req.estado());
        if (req.score() != null) {
            s.setScore(req.score());
        }
        if (req.nivelRiesgo() != null && !req.nivelRiesgo().isBlank()) {
            s.setNivelRiesgo(req.nivelRiesgo());
        }
        if (req.observacion() != null && !req.observacion().isBlank()) {
            s.setObservacion(req.observacion().trim());
        }
        s = repositorio.save(s);
        return new EstadoProcesoResponse(s.getIdSolicitud(), s.getEstado().name());
    }

    public Solicitud buscar(Long id) {
        return repositorio.findById(id).orElseThrow(() -> ApiException.noEncontrada(id));
    }

    Solicitud guardar(Solicitud s) {
        return repositorio.save(s);
    }

    static OffsetDateTime ahora() {
        return OffsetDateTime.now(LIMA).withNano(0);
    }
}
