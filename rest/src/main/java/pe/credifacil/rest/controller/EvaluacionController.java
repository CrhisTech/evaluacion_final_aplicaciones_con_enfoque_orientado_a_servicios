package pe.credifacil.rest.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.credifacil.rest.dto.PendienteResponse;
import pe.credifacil.rest.service.SolicitudService;

import java.util.List;

@RestController
@RequestMapping("/api/evaluaciones")
@Tag(name = "Evaluaciones", description = "Bandeja del analista de créditos")
public class EvaluacionController {

    private final SolicitudService solicitudService;

    public EvaluacionController(SolicitudService solicitudService) {
        this.solicitudService = solicitudService;
    }

    @GetMapping("/pendientes")
    @Operation(summary = "Solicitudes en revisión", description = "El total va en la cabecera X-Total-Count")
    public ResponseEntity<List<PendienteResponse>> pendientes(
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "page debe ser 0 o más") int page,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "size debe ser al menos 1")
            @Max(value = 100, message = "size debe ser como máximo 100") int size) {
        return ResponseEntity.ok()
                .header("X-Total-Count", String.valueOf(solicitudService.totalPendientes()))
                .body(solicitudService.pendientes(page, size));
    }
}
