package pe.credifacil.bpel.motor;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.namespace.QName;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lee los WSDL del proceso (el propio y los de cada partner) y guarda lo que el motor necesita:
 * mensajes y sus partes, operaciones de cada portType, partnerLinkTypes y alias de propiedades de correlación.
 */
public class CatalogoWsdl {

    public record Parte(String nombre, QName elemento) { }

    public record Operacion(String nombre, QName mensajeEntrada, QName mensajeSalida) { }

    public record Alias(QName mensaje, String parte, String consulta, Element contexto) { }

    private final Map<QName, List<Parte>> mensajes = new HashMap<>();
    private final Map<QName, Map<String, Operacion>> portTypes = new HashMap<>();
    private final Map<QName, Map<String, QName>> partnerLinkTypes = new HashMap<>();
    private final Map<QName, List<Alias>> aliases = new HashMap<>();

    public void cargar(String nombreArchivo, InputStream contenido) {
        Document doc = Xml.parse(contenido);
        Element raiz = doc.getDocumentElement();
        String tns = raiz.getAttribute("targetNamespace");

        for (Element m : Xml.hijos(raiz, Xml.WSDL_NS, "message")) {
            List<Parte> partes = Xml.hijos(m, Xml.WSDL_NS, "part").stream()
                    .map(p -> new Parte(p.getAttribute("name"), Xml.qname(p, p.getAttribute("element"))))
                    .toList();
            mensajes.put(new QName(tns, m.getAttribute("name")), partes);
        }

        for (Element pt : Xml.hijos(raiz, Xml.WSDL_NS, "portType")) {
            Map<String, Operacion> ops = new HashMap<>();
            for (Element op : Xml.hijos(pt, Xml.WSDL_NS, "operation")) {
                Element in = Xml.hijo(op, Xml.WSDL_NS, "input");
                Element out = Xml.hijo(op, Xml.WSDL_NS, "output");
                ops.put(op.getAttribute("name"), new Operacion(op.getAttribute("name"),
                        in == null ? null : Xml.qname(in, in.getAttribute("message")),
                        out == null ? null : Xml.qname(out, out.getAttribute("message"))));
            }
            portTypes.put(new QName(tns, pt.getAttribute("name")), ops);
        }

        for (Element plt : Xml.hijos(raiz, Xml.PLNK_NS, "partnerLinkType")) {
            Map<String, QName> roles = new HashMap<>();
            for (Element rol : Xml.hijos(plt, Xml.PLNK_NS, "role")) {
                roles.put(rol.getAttribute("name"), Xml.qname(rol, rol.getAttribute("portType")));
            }
            partnerLinkTypes.put(new QName(tns, plt.getAttribute("name")), roles);
        }

        for (Element pa : Xml.hijos(raiz, Xml.VPROP_NS, "propertyAlias")) {
            Element query = Xml.hijo(pa, Xml.VPROP_NS, "query");
            QName propiedad = Xml.qname(pa, pa.getAttribute("propertyName"));
            aliases.computeIfAbsent(propiedad, k -> new java.util.ArrayList<>())
                    .add(new Alias(Xml.qname(pa, pa.getAttribute("messageType")), pa.getAttribute("part"),
                            query.getTextContent().trim(), query));
        }
    }

    public List<Parte> partes(QName mensaje) {
        List<Parte> partes = mensajes.get(mensaje);
        if (partes == null) {
            throw new IllegalStateException("Mensaje WSDL no encontrado: " + mensaje);
        }
        return partes;
    }

    /** Las operaciones document/literal del proyecto tienen una sola parte. */
    public Parte parteUnica(QName mensaje) {
        return partes(mensaje).get(0);
    }

    public Operacion operacion(QName portType, String nombre) {
        Map<String, Operacion> ops = portTypes.get(portType);
        if (ops == null || !ops.containsKey(nombre)) {
            throw new IllegalStateException("Operación " + nombre + " no encontrada en el portType " + portType);
        }
        return ops.get(nombre);
    }

    public Map<String, Operacion> operaciones(QName portType) {
        return portTypes.getOrDefault(portType, Map.of());
    }

    public QName portTypeDelRol(QName partnerLinkType, String rol) {
        Map<String, QName> roles = partnerLinkTypes.get(partnerLinkType);
        if (roles == null || !roles.containsKey(rol)) {
            throw new IllegalStateException("Rol " + rol + " no encontrado en el partnerLinkType " + partnerLinkType);
        }
        return roles.get(rol);
    }

    public Alias alias(QName propiedad, QName mensaje) {
        return aliases.getOrDefault(propiedad, List.of()).stream()
                .filter(a -> a.mensaje().equals(mensaje))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No hay propertyAlias de " + propiedad + " para el mensaje " + mensaje));
    }
}
