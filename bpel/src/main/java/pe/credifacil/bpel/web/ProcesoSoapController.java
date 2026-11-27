package pe.credifacil.bpel.web;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.w3c.dom.Element;
import pe.credifacil.bpel.motor.FaultBpel;
import pe.credifacil.bpel.motor.Motor;
import pe.credifacil.bpel.motor.Xml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Publica el proceso BPEL como servicio web SOAP:
 *   POST /ws/proceso          → iniciarSolicitud, registrarDecisionAnalista, aceptarContrato
 *   GET  /ws/proceso.wsdl     → WSDL del proceso (importa los WSDL de los partners: /ws/identidad.wsdl, ...)
 * Se puede probar en SoapUI igual que los servicios del proyecto soap/.
 */
@RestController
public class ProcesoSoapController {

    private static final Logger log = LoggerFactory.getLogger(ProcesoSoapController.class);
    private static final MediaType TEXT_XML = MediaType.parseMediaType("text/xml;charset=UTF-8");

    private final Motor motor;

    public ProcesoSoapController(Motor motor) {
        this.motor = motor;
    }

    @PostMapping(value = "/ws/proceso", consumes = {"text/xml", "application/soap+xml", "application/xml"})
    public ResponseEntity<String> invocar(@RequestBody String sobre) {
        try {
            Element envelope = Xml.parse(sobre).getDocumentElement();
            Element body = Xml.hijo(envelope, Xml.SOAP_ENV_NS, "Body");
            Element payload = body == null ? null : Xml.hijos(body).stream().findFirst().orElse(null);
            if (payload == null) {
                return fault("Client", "El sobre SOAP no tiene Body");
            }
            Element respuesta = motor.recibir(payload);
            if (respuesta == null) {
                // Operación one-way: la instancia sigue sola
                return ResponseEntity.status(HttpStatus.ACCEPTED).contentType(TEXT_XML)
                        .body(sobre("")) ;
            }
            return ResponseEntity.ok().contentType(TEXT_XML).body(sobre(Xml.serializar(respuesta)));
        } catch (FaultBpel f) {
            log.warn("SOAP Fault {}: {}", f.getNombre().getLocalPart(), f.getMessage());
            return fault("Server", f.getNombre().getLocalPart() + ": " + f.getMessage());
        } catch (IllegalStateException e) {
            return fault("Client", e.getMessage());
        }
    }

    @GetMapping(value = "/ws/{nombre}.wsdl", produces = "text/xml")
    public ResponseEntity<String> wsdl(@PathVariable String nombre) throws IOException {
        String archivo = "proceso".equals(nombre) ? "ProcesoPrestamo" : nombre;
        ClassPathResource recurso = new ClassPathResource("proceso/wsdl/" + archivo + ".wsdl");
        if (!archivo.matches("[A-Za-z]+") || !recurso.exists()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().contentType(TEXT_XML).body(recurso.getContentAsString(StandardCharsets.UTF_8));
    }

    private static String sobre(String contenido) {
        return "<soapenv:Envelope xmlns:soapenv=\"" + Xml.SOAP_ENV_NS + "\"><soapenv:Header/><soapenv:Body>"
                + contenido + "</soapenv:Body></soapenv:Envelope>";
    }

    private static ResponseEntity<String> fault(String codigo, String mensaje) {
        String texto = mensaje == null ? "" : mensaje.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).contentType(TEXT_XML)
                .body(sobre("<soapenv:Fault><faultcode>soapenv:" + codigo + "</faultcode><faultstring xml:lang=\"es\">"
                        + texto + "</faultstring></soapenv:Fault>"));
    }
}
