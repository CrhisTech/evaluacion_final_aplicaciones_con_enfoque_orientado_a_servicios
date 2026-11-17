package pe.credifacil.soap.endpoint;

import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import pe.credifacil.soap.evaluacion.CalcularScoreRequest;
import pe.credifacil.soap.evaluacion.CalcularScoreResponse;
import pe.credifacil.soap.evaluacion.Decision;
import pe.credifacil.soap.evaluacion.NivelRiesgo;
import pe.credifacil.soap.service.EvaluacionCrediticiaService;

@Endpoint
public class EvaluacionCrediticiaEndpoint {

    private static final String NAMESPACE = "http://credifacil.pe/soap/evaluacion";

    private final EvaluacionCrediticiaService service;

    public EvaluacionCrediticiaEndpoint(EvaluacionCrediticiaService service) {
        this.service = service;
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "calcularScoreRequest")
    @ResponsePayload
    public CalcularScoreResponse calcularScore(@RequestPayload CalcularScoreRequest request) {
        var resultado = service.calcular(request.getIngresoMensual(), request.getDeudaTotal(),
                request.getCalificacionSBS().value(), request.getMonto(), request.getPlazoMeses());

        CalcularScoreResponse response = new CalcularScoreResponse();
        response.setScore(resultado.score());
        response.setNivelRiesgo(NivelRiesgo.fromValue(resultado.nivelRiesgo()));
        response.setDecision(Decision.fromValue(resultado.decision()));
        return response;
    }
}
