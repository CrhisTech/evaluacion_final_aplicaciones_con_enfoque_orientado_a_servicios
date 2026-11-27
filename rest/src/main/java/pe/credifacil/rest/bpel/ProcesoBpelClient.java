package pe.credifacil.rest.bpel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import pe.credifacil.rest.model.Solicitud;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cliente SOAP del proceso BPEL ProcesoPrestamo (bpel/, puerto 8083).
 * La API REST es la puerta de entrada del portal: registra los datos en la BD y le avisa al proceso.
 *  - iniciarSolicitud          → crea la instancia del proceso (síncrona, responde EN_EVALUACION)
 *  - registrarDecisionAnalista → despierta a la instancia que espera al analista (one-way)
 *  - aceptarContrato           → despierta a la instancia que espera la firma (one-way)
 * Si el motor BPEL no está levantado, la API sigue funcionando y solo deja un aviso en el log.
 */
@Component
public class ProcesoBpelClient {

    private static final Logger log = LoggerFactory.getLogger(ProcesoBpelClient.class);
    private static final String NS = "http://credifacil.pe/bpel/prestamo";
    private static final Pattern ESTADO = Pattern.compile("<(?:\\w+:)?estado>([^<]+)</");
    private static final Pattern FAULT = Pattern.compile("<faultstring[^>]*>([^<]*)</faultstring>");

    private final RestClient http;
    private final boolean habilitado;

    public ProcesoBpelClient(@Value("${credifacil.bpel.url}") String url,
                             @Value("${credifacil.bpel.habilitado:true}") boolean habilitado) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(20000);
        this.http = RestClient.builder().baseUrl(url).requestFactory(factory).build();
        this.habilitado = habilitado;
    }

    /** @return el estado que respondió el proceso (EN_EVALUACION) o null si no se pudo iniciar. */
    public String iniciarSolicitud(Solicitud s) {
        String payload = "<pp:iniciarSolicitudRequest xmlns:pp=\"" + NS + "\">"
                + campo("idSolicitud", s.getIdSolicitud())
                + campo("dni", s.getDni())
                + campo("nombres", s.getNombres())
                + campo("apellidos", s.getApellidos())
                + campo("fechaNacimiento", s.getFechaNacimiento())
                + campo("email", s.getEmail())
                + campo("telefono", s.getTelefono())
                + campo("ingresoMensual", s.getIngresoMensual().toPlainString())
                + campo("monto", s.getMonto().toPlainString())
                + campo("plazoMeses", s.getPlazoMeses())
                + campo("cuentaCCI", s.getCuentaCCI())
                + "</pp:iniciarSolicitudRequest>";
        String respuesta = enviar("iniciarSolicitud", s.getIdSolicitud(), payload);
        if (respuesta == null) {
            return null;
        }
        Matcher m = ESTADO.matcher(respuesta);
        return m.find() ? m.group(1) : null;
    }

    public void registrarDecisionAnalista(Long idSolicitud, String decision, String comentario, String idAnalista) {
        enviar("registrarDecisionAnalista", idSolicitud, "<pp:registrarDecisionAnalistaRequest xmlns:pp=\"" + NS + "\">"
                + campo("idSolicitud", idSolicitud)
                + campo("decision", decision)
                + campo("comentario", comentario)
                + campo("idAnalista", idAnalista)
                + "</pp:registrarDecisionAnalistaRequest>");
    }

    public void aceptarContrato(Long idSolicitud, String idContrato) {
        enviar("aceptarContrato", idSolicitud, "<pp:aceptarContratoRequest xmlns:pp=\"" + NS + "\">"
                + campo("idSolicitud", idSolicitud)
                + campo("idContrato", idContrato)
                + "</pp:aceptarContratoRequest>");
    }

    private String enviar(String operacion, Long idSolicitud, String payload) {
        if (!habilitado) {
            return null;
        }
        String sobre = "<soapenv:Envelope xmlns:soapenv=\"http://schemas.xmlsoap.org/soap/envelope/\">"
                + "<soapenv:Header/><soapenv:Body>" + payload + "</soapenv:Body></soapenv:Envelope>";
        try {
            String respuesta = http.post()
                    .contentType(MediaType.parseMediaType("text/xml;charset=UTF-8"))
                    .header("SOAPAction", "\"\"")
                    .body(sobre)
                    .retrieve()
                    .body(String.class);
            log.info("Proceso BPEL ← {} (solicitud {})", operacion, idSolicitud);
            return respuesta == null ? "" : respuesta;
        } catch (RestClientResponseException e) {
            Matcher m = FAULT.matcher(e.getResponseBodyAsString());
            log.warn("El proceso BPEL rechazó {} de la solicitud {}: {}", operacion, idSolicitud,
                    m.find() ? m.group(1) : e.getStatusText());
        } catch (Exception e) {
            log.warn("No se pudo avisar al proceso BPEL ({} de la solicitud {}): {}. ¿Está levantado bpel/ en el puerto 8083?",
                    operacion, idSolicitud, e.getMessage());
        }
        return null;
    }

    private static String campo(String nombre, Object valor) {
        String texto = valor == null ? "" : valor.toString()
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<pp:" + nombre + ">" + texto + "</pp:" + nombre + ">";
    }
}
