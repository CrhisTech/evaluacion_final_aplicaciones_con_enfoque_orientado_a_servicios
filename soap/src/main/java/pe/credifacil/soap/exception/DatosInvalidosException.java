package pe.credifacil.soap.exception;

import org.springframework.ws.soap.server.endpoint.annotation.FaultCode;
import org.springframework.ws.soap.server.endpoint.annotation.SoapFault;

/** Datos que cumplen el XSD pero no las reglas de negocio. Se devuelve como SOAP Fault de tipo Client. */
@SoapFault(faultCode = FaultCode.CLIENT)
public class DatosInvalidosException extends RuntimeException {

    public DatosInvalidosException(String mensaje) {
        super(mensaje);
    }
}
