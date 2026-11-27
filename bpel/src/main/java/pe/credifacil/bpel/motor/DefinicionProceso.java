package pe.credifacil.bpel.motor;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.namespace.QName;
import java.io.InputStream;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** El archivo .bpel ya leído: partnerLinks, variables, conjuntos de correlación y la actividad principal. */
public class DefinicionProceso {

    public record PartnerLink(String nombre, QName tipo, String miRol, String rolPartner) { }

    private final String nombre;
    private final String texto;
    private final Element raiz;
    private final Element actividadPrincipal;
    private final Map<String, PartnerLink> partnerLinks = new LinkedHashMap<>();
    private final Map<String, QName> variables = new LinkedHashMap<>();
    private final Map<String, List<QName>> correlaciones = new LinkedHashMap<>();

    public DefinicionProceso(String texto, InputStream contenido) {
        this.texto = texto;
        Document doc = Xml.parse(contenido);
        this.raiz = doc.getDocumentElement();
        this.nombre = raiz.getAttribute("name");

        Element pls = Xml.hijo(raiz, Xml.BPEL_NS, "partnerLinks");
        for (Element pl : Xml.hijos(pls, Xml.BPEL_NS, "partnerLink")) {
            partnerLinks.put(pl.getAttribute("name"), new PartnerLink(pl.getAttribute("name"),
                    Xml.qname(pl, pl.getAttribute("partnerLinkType")),
                    vacioANull(pl.getAttribute("myRole")), vacioANull(pl.getAttribute("partnerRole"))));
        }

        Element vars = Xml.hijo(raiz, Xml.BPEL_NS, "variables");
        for (Element v : Xml.hijos(vars, Xml.BPEL_NS, "variable")) {
            variables.put(v.getAttribute("name"), Xml.qname(v, v.getAttribute("messageType")));
        }

        Element css = Xml.hijo(raiz, Xml.BPEL_NS, "correlationSets");
        if (css != null) {
            for (Element cs : Xml.hijos(css, Xml.BPEL_NS, "correlationSet")) {
                correlaciones.put(cs.getAttribute("name"), Arrays.stream(cs.getAttribute("properties").trim().split("\\s+"))
                        .map(p -> Xml.qname(cs, p)).toList());
            }
        }

        this.actividadPrincipal = Xml.hijos(raiz).stream()
                .filter(e -> Xml.BPEL_NS.equals(e.getNamespaceURI()))
                .filter(e -> !List.of("import", "partnerLinks", "variables", "correlationSets", "faultHandlers")
                        .contains(e.getLocalName()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("El proceso no tiene actividad principal"));
    }

    private static String vacioANull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    /** Primer &lt;receive createInstance="yes"&gt; del proceso. */
    public Element receiveInicial() {
        var lista = actividadPrincipal.getElementsByTagNameNS(Xml.BPEL_NS, "receive");
        for (int i = 0; i < lista.getLength(); i++) {
            Element r = (Element) lista.item(i);
            if ("yes".equals(r.getAttribute("createInstance"))) {
                return r;
            }
        }
        throw new IllegalStateException("El proceso no tiene un <receive createInstance=\"yes\">");
    }

    public String getNombre() { return nombre; }
    public String getTexto() { return texto; }
    public Element getRaiz() { return raiz; }
    public Element getActividadPrincipal() { return actividadPrincipal; }
    public Map<String, PartnerLink> getPartnerLinks() { return partnerLinks; }
    public PartnerLink partnerLink(String nombre) {
        PartnerLink pl = partnerLinks.get(nombre);
        if (pl == null) {
            throw new IllegalStateException("partnerLink no declarado: " + nombre);
        }
        return pl;
    }
    public QName tipoVariable(String nombre) {
        QName tipo = variables.get(nombre);
        if (tipo == null) {
            throw FaultBpel.estandar("uninitializedVariable", "Variable no declarada: " + nombre);
        }
        return tipo;
    }
    public Map<String, QName> getVariables() { return variables; }
    public List<QName> propiedades(String correlationSet) {
        List<QName> props = correlaciones.get(correlationSet);
        if (props == null) {
            throw new IllegalStateException("correlationSet no declarado: " + correlationSet);
        }
        return props;
    }
}
