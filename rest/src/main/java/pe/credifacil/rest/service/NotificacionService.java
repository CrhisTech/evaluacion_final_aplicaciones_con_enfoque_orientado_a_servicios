package pe.credifacil.rest.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import pe.credifacil.rest.dto.NotificacionRequest;
import pe.credifacil.rest.dto.NotificacionResponse;
import pe.credifacil.rest.exception.ApiException;

import java.util.concurrent.atomic.AtomicLong;

/** Simula el envío de correos y SMS: valida el destinatario y deja el mensaje en el log. */
@Service
public class NotificacionService {

    private static final Logger log = LoggerFactory.getLogger(NotificacionService.class);
    private final AtomicLong secuencia = new AtomicLong(0);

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
        String id = "NOT-" + String.format("%06d", secuencia.incrementAndGet());
        log.info("[{}] {} a {} con plantilla {} y datos {}", id, req.canal(), destinatario, req.plantilla(), req.datos());
        return new NotificacionResponse(id, "ENVIADA");
    }
}
