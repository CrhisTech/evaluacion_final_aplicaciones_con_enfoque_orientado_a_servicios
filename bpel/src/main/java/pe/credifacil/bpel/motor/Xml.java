package pe.credifacil.bpel.motor;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.namespace.QName;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.InputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;

/** Utilidades DOM usadas por el motor. */
public final class Xml {

    public static final String BPEL_NS = "http://docs.oasis-open.org/wsbpel/2.0/process/executable";
    public static final String WSDL_NS = "http://schemas.xmlsoap.org/wsdl/";
    public static final String SOAP_ENV_NS = "http://schemas.xmlsoap.org/soap/envelope/";
    public static final String PLNK_NS = "http://docs.oasis-open.org/wsbpel/2.0/plnktype";
    public static final String VPROP_NS = "http://docs.oasis-open.org/wsbpel/2.0/varprop";

    private static final DocumentBuilderFactory FACTORY = DocumentBuilderFactory.newInstance();

    static {
        FACTORY.setNamespaceAware(true);
        try {
            FACTORY.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            FACTORY.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            // Nodos completos desde el inicio: las ramas de un <flow> leen variables en paralelo
            FACTORY.setFeature("http://apache.org/xml/features/dom/defer-node-expansion", false);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private Xml() { }

    private static DocumentBuilder builder() {
        try {
            return FACTORY.newDocumentBuilder();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    public static Document parse(InputStream in) {
        try (in) {
            return builder().parse(in);
        } catch (Exception e) {
            throw new IllegalStateException("XML inválido: " + e.getMessage(), e);
        }
    }

    public static Document parse(String xml) {
        try {
            return builder().parse(new InputSource(new StringReader(xml)));
        } catch (Exception e) {
            throw new IllegalStateException("XML inválido: " + e.getMessage(), e);
        }
    }

    public static Document nuevoDocumento() {
        return builder().newDocument();
    }

    /** Copia el elemento a un documento propio (cada parte de un mensaje vive en su propio documento). */
    public static Element copiaIndependiente(Element origen) {
        Document doc = nuevoDocumento();
        Element copia = (Element) doc.importNode(origen, true);
        doc.appendChild(copia);
        return copia;
    }

    public static List<Element> hijos(Element padre) {
        List<Element> lista = new ArrayList<>();
        NodeList nodos = padre.getChildNodes();
        for (int i = 0; i < nodos.getLength(); i++) {
            if (nodos.item(i) instanceof Element e) {
                lista.add(e);
            }
        }
        return lista;
    }

    public static List<Element> hijos(Element padre, String ns, String local) {
        return hijos(padre).stream()
                .filter(e -> local.equals(e.getLocalName()) && ns.equals(e.getNamespaceURI()))
                .toList();
    }

    public static Element hijo(Element padre, String ns, String local) {
        return hijos(padre, ns, local).stream().findFirst().orElse(null);
    }

    public static boolean tieneHijosElemento(Element e) {
        return !hijos(e).isEmpty();
    }

    /** Convierte "prefijo:local" a QName usando los namespaces declarados en el contexto del elemento. */
    public static QName qname(Element contexto, String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        int i = valor.indexOf(':');
        String prefijo = i < 0 ? "" : valor.substring(0, i);
        String local = i < 0 ? valor : valor.substring(i + 1);
        String ns = contexto.lookupNamespaceURI(prefijo.isEmpty() ? null : prefijo);
        return new QName(ns == null ? "" : ns, local);
    }

    public static QName qname(Element e) {
        return new QName(e.getNamespaceURI(), e.getLocalName());
    }

    public static String texto(Node n) {
        return n == null ? null : n.getTextContent();
    }

    /** Quita los nodos de texto que solo tienen espacios (sangría del XML original) para mostrarlo limpio. */
    private static void quitarEspacios(Node nodo) {
        NodeList hijos = nodo.getChildNodes();
        for (int i = hijos.getLength() - 1; i >= 0; i--) {
            Node h = hijos.item(i);
            if (h.getNodeType() == Node.TEXT_NODE && h.getTextContent().isBlank() && hijos.getLength() > 1) {
                nodo.removeChild(h);
            } else if (h.getNodeType() == Node.ELEMENT_NODE) {
                quitarEspacios(h);
            }
        }
    }

    public static String serializar(Node nodo) {
        if (nodo == null) {
            return null;
        }
        try {
            Transformer t = TransformerFactory.newInstance().newTransformer();
            t.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            t.setOutputProperty(OutputKeys.INDENT, "yes");
            t.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "2");
            Node copia = nodo.cloneNode(true);
            quitarEspacios(copia);
            StringWriter sw = new StringWriter();
            t.transform(new DOMSource(copia), new StreamResult(sw));
            return sw.toString().replaceAll("(?m)^[ \\t]*\\r?\\n", "").trim();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
