package pe.credifacil.soap.endpoint;

import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import pe.credifacil.soap.desembolso.EstadoDesembolso;
import pe.credifacil.soap.desembolso.RegistrarDesembolsoRequest;
import pe.credifacil.soap.desembolso.RegistrarDesembolsoResponse;
import pe.credifacil.soap.service.DesembolsoService;

import javax.xml.datatype.DatatypeFactory;
import java.util.GregorianCalendar;

@Endpoint
public class DesembolsoEndpoint {

    private static final String NAMESPACE = "http://credifacil.pe/soap/desembolso";

    private final DesembolsoService service;
    private final DatatypeFactory datatypeFactory = DatatypeFactory.newDefaultInstance();

    public DesembolsoEndpoint(DesembolsoService service) {
        this.service = service;
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "registrarDesembolsoRequest")
    @ResponsePayload
    public RegistrarDesembolsoResponse registrarDesembolso(@RequestPayload RegistrarDesembolsoRequest request) {
        var operacion = service.registrar(request.getIdPrestamo().trim(), request.getCuentaCCI().trim(),
                request.getMonto(), request.getMoneda().trim());

        RegistrarDesembolsoResponse response = new RegistrarDesembolsoResponse();
        response.setIdOperacion(operacion.idOperacion());
        response.setEstado(EstadoDesembolso.fromValue(operacion.estado()));
        response.setFechaHora(datatypeFactory.newXMLGregorianCalendar(
                GregorianCalendar.from(operacion.fechaHora().toZonedDateTime())));
        return response;
    }
}
