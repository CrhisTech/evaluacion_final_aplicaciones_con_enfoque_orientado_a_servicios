package pe.credifacil.rest.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import pe.credifacil.rest.dto.*;
import pe.credifacil.rest.service.ContratoService;
import pe.credifacil.rest.service.SolicitudService;

import java.net.URI;

@RestController
@RequestMapping("/api/solicitudes")
@Tag(name = "Solicitudes", description = "Registro, consulta, evaluación y contrato de solicitudes")
public class SolicitudController {

    private final SolicitudService solicitudService;
    private final ContratoService contratoService;

    public SolicitudController(SolicitudService solicitudService, ContratoService contratoService) {
        this.solicitudService = solicitudService;
        this.contratoService = contratoService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar solicitud", description = "Tarea BPMN: Registrar solicitud")
    public ResponseEntity<SolicitudRegistradaResponse> registrar(@Valid @RequestBody SolicitudRequest request) {
        SolicitudRegistradaResponse respuesta = solicitudService.registrar(request);
        URI ubicacion = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(respuesta.idSolicitud()).toUri();
        return ResponseEntity.created(ubicacion).body(respuesta);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar estado de una solicitud")
    public SolicitudResponse consultar(@PathVariable Long id) {
        return solicitudService.consultar(id);
    }

    @PutMapping("/{id}/evaluacion")
    @Operation(summary = "Registrar la decisión del analista", description = "Tarea BPMN: Evaluar solicitud")
    public EvaluacionResponse evaluar(@PathVariable Long id, @Valid @RequestBody EvaluacionRequest request) {
        return solicitudService.evaluar(id, request);
    }

    @PutMapping("/{id}/estado")
    @Operation(summary = "Actualizar el estado desde el proceso BPEL",
            description = "Uso interno: lo invoca el proceso ProcesoPrestamo (bpel/) al avanzar la solicitud")
    public EstadoProcesoResponse actualizarEstado(@PathVariable Long id, @Valid @RequestBody EstadoProcesoRequest request) {
        return solicitudService.actualizarDesdeProceso(id, request);
    }

    @GetMapping("/{id}/contrato")
    @Operation(summary = "Obtener contrato y cronograma", description = "Tarea BPMN: Generar cronograma y contrato")
    public ContratoResponse contrato(@PathVariable Long id) {
        return contratoService.obtener(id);
    }

    @PostMapping("/{id}/aceptacion")
    @Operation(summary = "Aceptar contrato con OTP", description = "Tarea BPMN: Aceptar contrato")
    public AceptacionResponse aceptar(@PathVariable Long id, @Valid @RequestBody AceptacionRequest request) {
        return contratoService.aceptar(id, request);
    }
}
