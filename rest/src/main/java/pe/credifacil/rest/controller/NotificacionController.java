package pe.credifacil.rest.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.credifacil.rest.dto.NotificacionRequest;
import pe.credifacil.rest.dto.NotificacionResponse;
import pe.credifacil.rest.service.NotificacionService;

@RestController
@RequestMapping("/api/notificaciones")
@Tag(name = "Notificaciones", description = "Envío simulado de correos y SMS")
public class NotificacionController {

    private final NotificacionService notificacionService;

    public NotificacionController(NotificacionService notificacionService) {
        this.notificacionService = notificacionService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Enviar notificación", description = "Tareas BPMN: Notificar rechazo / Notificar desembolso")
    public NotificacionResponse enviar(@Valid @RequestBody NotificacionRequest request) {
        return notificacionService.enviar(request);
    }
}
