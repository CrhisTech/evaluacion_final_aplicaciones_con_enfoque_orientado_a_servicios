package pe.credifacil.bpel.motor;

import org.w3c.dom.Element;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

/** deploy.xml ya leído: dónde está cada partner y cómo se le habla (SOAP o REST). */
public class Despliegue {

    public enum Binding { SOAP, REST }

    public record OperacionRest(String metodo, String ruta) { }

    public record Destino(String partnerLink, Binding binding, String endpoint, Map<String, OperacionRest> operaciones) { }

    private final String archivoProceso;
    private final String rutaPropia;
    private final String wsdlPropio;
    private final Map<String, Destino> destinos = new HashMap<>();

    public Despliegue(InputStream contenido, UnaryOperator<String> resolverPropiedades) {
        Element raiz = Xml.parse(contenido).getDocumentElement();
        this.archivoProceso = raiz.getAttribute("archivo");
        Element provee = Xml.hijos(raiz).stream().filter(e -> "provee".equals(e.getLocalName())).findFirst().orElseThrow();
        this.rutaPropia = provee.getAttribute("ruta");
        this.wsdlPropio = provee.getAttribute("wsdl");

        for (Element inv : Xml.hijos(raiz).stream().filter(e -> "invoca".equals(e.getLocalName())).toList()) {
            Map<String, OperacionRest> ops = new HashMap<>();
            for (Element op : Xml.hijos(inv)) {
                ops.put(op.getAttribute("nombre"), new OperacionRest(op.getAttribute("metodo"), op.getAttribute("ruta")));
            }
            String endpoint = resolverPropiedades.apply(inv.getAttribute("endpoint"));
            destinos.put(inv.getAttribute("partnerLink"), new Destino(inv.getAttribute("partnerLink"),
                    Binding.valueOf(inv.getAttribute("binding")), endpoint, ops));
        }
    }

    public Destino destino(String partnerLink) {
        Destino d = destinos.get(partnerLink);
        if (d == null) {
            throw new IllegalStateException("El partnerLink " + partnerLink + " no está en deploy.xml");
        }
        return d;
    }

    public Map<String, Destino> getDestinos() { return destinos; }
    public String getArchivoProceso() { return archivoProceso; }
    public String getRutaPropia() { return rutaPropia; }
    public String getWsdlPropio() { return wsdlPropio; }
}
