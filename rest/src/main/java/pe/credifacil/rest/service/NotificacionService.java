package pe.credifacil.rest.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import pe.credifacil.rest.dto.NotificacionRequest;
import pe.credifacil.rest.dto.NotificacionResponse;
import pe.credifacil.rest.exception.ApiException;
import pe.credifacil.rest.model.Notificacion;
import pe.credifacil.rest.repository.NotificacionRepository;

/** Simula el envío de correos y SMS: valida el destinatario, lo guarda en cre_notificacion y deja el mensaje en el log. */
@Service
public class NotificacionService {

    private static final Logger log = LoggerFactory.getLogger(NotificacionService.class);
    private final NotificacionRepository repositorio;

    public NotificacionService(NotificacionRepository repositorio) {
        this.repositorio = repositorio;
    }

    public NotificacionResponse enviar(NotificacionRequest req) {
        String destinatario = req.destinatario().trim();
        if (req.canal() == NotificacionRequest.Canal.EMAIL
                && !destinatario.matches("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+")) {
            throw ApiException.datosInvalidos("DESTINATARIO_INVALIDO", "Para EMAIL el destinatario debe ser un correo válido");
        }
        if (req.canal() == NotificacionRequest.Canal.SMS && !destinatario.matches("9\\d{8}")) {
            throw ApiException.datosInvalidos("DESTINATARIO_INVALIDO",
                    "Para SMS el destinatario debe ser un celular de 9 dígitos que empiece con 9");
        }
        Notificacion n = repositorio.save(new Notificacion(destinatario, req.canal().name(), req.plantilla().name(),
                req.datos() == null ? null : req.datos().toString(), "ENVIADA", SolicitudService.ahora()));
        String id = "NOT-" + String.format("%06d", n.getIdNotificacion());
        log.info("[{}] {} a {} con plantilla {} y datos {}", id, req.canal(), destinatario, req.plantilla(), req.datos());
        return new NotificacionResponse(id, "ENVIADA");
    }
}
