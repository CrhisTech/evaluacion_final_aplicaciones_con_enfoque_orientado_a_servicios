package pe.credifacil.bpel.motor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.namespace.QName;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Iterator;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hace la llamada real de un &lt;invoke&gt;:
 *  - SOAP: envuelve el mensaje en un sobre SOAP 1.1 y lo envía por HTTP POST.
 *  - REST: convierte el mensaje XML a JSON, llama al verbo/ruta del deploy.xml y convierte la respuesta JSON a XML.
 */
public class InvocadorServicios {

    /** Lo que se registra en la traza: a dónde se llamó y qué viajó de ida y de vuelta. */
    public record Resultado(Element respuesta, String destino, String peticion, String respuestaTexto) { }

    private static final Pattern PARAMETRO_RUTA = Pattern.compile("\\{(\\w+)}");

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .version(HttpClient.Version.HTTP_1_1)
            .build();
    private final ObjectMapper json = new ObjectMapper();

    // ===================================================== SOAP

    public Resultado soap(String endpoint, Element payload) {
        String sobre = "<soapenv:Envelope xmlns:soapenv=\"" + Xml.SOAP_ENV_NS + "\">"
                + "<soapenv:Header/><soapenv:Body>" + Xml.serializar(payload) + "</soapenv:Body></soapenv:Envelope>";
        HttpResponse<String> resp = enviar(HttpRequest.newBuilder(URI.create(endpoint))
                .header("Content-Type", "text/xml; charset=utf-8")
                .header("SOAPAction", "\"\"")
                .POST(HttpRequest.BodyPublishers.ofString(sobre, StandardCharsets.UTF_8)), endpoint);

        Document doc;
        try {
            doc = Xml.parse(resp.body());
        } catch (Exception e) {
            throw FaultBpel.invocacion("Respuesta no SOAP de " + endpoint + " (HTTP " + resp.statusCode() + ")");
        }
        Element body = Xml.hijo(doc.getDocumentElement(), Xml.SOAP_ENV_NS, "Body");
        Element contenido = body == null ? null : Xml.hijos(body).stream().findFirst().orElse(null);
        if (contenido == null) {
            throw FaultBpel.invocacion("Sobre SOAP sin Body desde " + endpoint);
        }
        if ("Fault".equals(contenido.getLocalName()) && Xml.SOAP_ENV_NS.equals(contenido.getNamespaceURI())) {
            Element faultstring = Xml.hijos(contenido).stream()
                    .filter(e -> "faultstring".equals(e.getLocalName())).findFirst().orElse(null);
            throw FaultBpel.invocacion("SOAP Fault de " + endpoint + ": "
                    + (faultstring == null ? "(sin detalle)" : faultstring.getTextContent()));
        }
        return new Resultado(contenido, "POST " + endpoint, Xml.serializar(payload), Xml.serializar(contenido));
    }

    // ===================================================== REST

    public Resultado rest(String base, Despliegue.OperacionRest op, Element payload, QName elementoRespuesta) {
        ObjectNode cuerpo = aJson(payload);
        Matcher m = PARAMETRO_RUTA.matcher(op.ruta());
        StringBuilder ruta = new StringBuilder();
        while (m.find()) {
            JsonNode valor = cuerpo.get(m.group(1));
            if (valor == null) {
                throw FaultBpel.selectionFailure("Falta " + m.group(1) + " para armar la ruta " + op.ruta());
            }
            m.appendReplacement(ruta, Matcher.quoteReplacement(valor.asText()));
        }
        m.appendTail(ruta);
        String url = base + ruta;

        String cuerpoTexto;
        try {
            cuerpoTexto = json.writerWithDefaultPrettyPrinter().writeValueAsString(cuerpo);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        HttpResponse<String> resp = enviar(HttpRequest.newBuilder(URI.create(url))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .method(op.metodo(), HttpRequest.BodyPublishers.ofString(cuerpoTexto, StandardCharsets.UTF_8)), url);

        if (resp.statusCode() >= 400) {
            throw FaultBpel.invocacion("HTTP " + resp.statusCode() + " de " + op.metodo() + " " + url + ": " + resp.body());
        }
        Element respuesta;
        try {
            JsonNode nodo = resp.body() == null || resp.body().isBlank() ? json.createObjectNode() : json.readTree(resp.body());
            Document doc = Xml.nuevoDocumento();
            respuesta = doc.createElementNS(elementoRespuesta.getNamespaceURI(), "api:" + elementoRespuesta.getLocalPart());
            doc.appendChild(respuesta);
            aXml(nodo, respuesta);
            return new Resultado(respuesta, op.metodo() + " " + url, cuerpoTexto,
                    "HTTP " + resp.statusCode() + "\n" + json.writerWithDefaultPrettyPrinter().writeValueAsString(nodo));
        } catch (FaultBpel f) {
            throw f;
        } catch (Exception e) {
            throw FaultBpel.invocacion("Respuesta JSON inválida de " + url + ": " + e.getMessage());
        }
    }

    /** &lt;a&gt;&lt;b&gt;1&lt;/b&gt;&lt;c&gt;&lt;d&gt;x&lt;/d&gt;&lt;/c&gt;&lt;/a&gt; → {"b":"1","c":{"d":"x"}}. Los elementos vacíos no se envían. */
    private ObjectNode aJson(Element elemento) {
        ObjectNode obj = json.createObjectNode();
        for (Element hijo : Xml.hijos(elemento)) {
            if (Xml.tieneHijosElemento(hijo)) {
                obj.set(hijo.getLocalName(), aJson(hijo));
            } else {
                String texto = hijo.getTextContent().trim();
                if (!texto.isEmpty()) {
                    obj.put(hijo.getLocalName(), texto);
                }
            }
        }
        return obj;
    }

    private void aXml(JsonNode nodo, Element destino) {
        Iterator<Map.Entry<String, JsonNode>> campos = nodo.fields();
        while (campos.hasNext()) {
            var campo = campos.next();
            Element hijo = destino.getOwnerDocument().createElementNS(destino.getNamespaceURI(), "api:" + campo.getKey());
            destino.appendChild(hijo);
            if (campo.getValue().isObject()) {
                aXml(campo.getValue(), hijo);
            } else if (!campo.getValue().isNull()) {
                hijo.setTextContent(campo.getValue().isContainerNode() ? campo.getValue().toString() : campo.getValue().asText());
            }
        }
    }

    // ===================================================== HTTP

    private HttpResponse<String> enviar(HttpRequest.Builder peticion, String destino) {
        try {
            return http.send(peticion.timeout(Duration.ofSeconds(15)).build(),
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw FaultBpel.invocacion("Llamada interrumpida a " + destino);
        } catch (Exception e) {
            throw FaultBpel.invocacion("No se pudo conectar con " + destino + " (" + e.getClass().getSimpleName()
                    + "). ¿Está levantado el servicio?");
        }
    }
}
