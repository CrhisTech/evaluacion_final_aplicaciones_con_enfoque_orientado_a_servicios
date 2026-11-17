package pe.credifacil.soap.endpoint;

import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import pe.credifacil.soap.identidad.ValidarIdentidadRequest;
import pe.credifacil.soap.identidad.ValidarIdentidadResponse;
import pe.credifacil.soap.service.ValidacionIdentidadService;

import javax.xml.datatype.XMLGregorianCalendar;
import java.time.LocalDate;

@Endpoint
public class ValidacionIdentidadEndpoint {

    private static final String NAMESPACE = "http://credifacil.pe/soap/identidad";

    private final ValidacionIdentidadService service;

    public ValidacionIdentidadEndpoint(ValidacionIdentidadService service) {
        this.service = service;
    }

    @PayloadRoot(namespace = NAMESPACE, localPart = "validarIdentidadRequest")
    @ResponsePayload
    public ValidarIdentidadResponse validarIdentidad(@RequestPayload ValidarIdentidadRequest request) {
        XMLGregorianCalendar fecha = request.getFechaNacimiento();
        var resultado = service.validar(request.getDni(), request.getNombres(), request.getApellidos(),
                LocalDate.of(fecha.getYear(), fecha.getMonth(), fecha.getDay()));

        ValidarIdentidadResponse response = new ValidarIdentidadResponse();
        response.setIdentidadValida(resultado.identidadValida());
        response.setNombreCompleto(resultado.nombreCompleto());
        response.setMensaje(resultado.mensaje());
        return response;
    }
}
