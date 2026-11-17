package pe.credifacil.soap.endpoint;

import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import pe.credifacil.soap.centralriesgo.CalificacionSBS;
import pe.credifacil.soap.centralriesgo.ConsultarHistorialRequest;
import pe.credifacil.soap.centralriesgo.ConsultarHistorialResponse;
import pe.credifacil.soap.service.CentralRiesgoService;

@Endpoint
public class CentralRiesgoEndpoint {

    private static final String NAMESPACE = "http://credifacil.pe/soap/centralriesgo";

    private final CentralRiesgoService service;

    public CentralRiesgoEndpoint(CentralRiesgoService service) {
        this.service = service;
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "consultarHistorialRequest")
    @ResponsePayload
    public ConsultarHistorialResponse consultarHistorial(@RequestPayload ConsultarHistorialRequest request) {
        var historial = service.consultar(request.getTipoDocumento().value(), request.getNumeroDocumento().trim());

        ConsultarHistorialResponse response = new ConsultarHistorialResponse();
        response.setCalificacionSBS(CalificacionSBS.fromValue(historial.calificacionSBS()));
        response.setDeudaTotal(historial.deudaTotal());
        response.setNumeroEntidades(historial.numeroEntidades());
        response.setDiasMoraMaximo(historial.diasMoraMaximo());
        return response;
    }
}
