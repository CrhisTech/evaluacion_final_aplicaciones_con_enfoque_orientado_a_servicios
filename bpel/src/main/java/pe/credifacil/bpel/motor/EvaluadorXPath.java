package pe.credifacil.bpel.motor;

import org.w3c.dom.Element;
import org.w3c.dom.Node;

import javax.xml.XMLConstants;
import javax.xml.namespace.NamespaceContext;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathEvaluationResult;
import javax.xml.xpath.XPathFactory;
import javax.xml.xpath.XPathNodes;
import java.util.Iterator;
import java.util.function.BiFunction;

/**
 * Evalúa expresiones XPath 1.0 de BPEL 2.0 (lenguaje por defecto del estándar).
 * Una referencia "$variable.parte" se resuelve con el elemento de esa parte del mensaje,
 * así que "$solicitudIn.parameters/pp:dni" devuelve el nodo dni de la solicitud.
 */
public final class EvaluadorXPath {

    private static final ThreadLocal<XPathFactory> FACTORY = ThreadLocal.withInitial(XPathFactory::newInstance);

    private EvaluadorXPath() { }

    /**
     * @param expresion   texto XPath
     * @param contextoNs  elemento del .bpel/.wsdl donde está escrita la expresión (de ahí salen los prefijos)
     * @param nodoContexto nodo sobre el que se evalúan las rutas relativas (puede ser null)
     * @param variables   resuelve (variable, parte) → elemento
     */
    public static Object evaluar(String expresion, Element contextoNs, Node nodoContexto,
                                 BiFunction<String, String, Element> variables) {
        XPath xpath = FACTORY.get().newXPath();
        xpath.setNamespaceContext(new ContextoNamespaces(contextoNs));
        xpath.setXPathVariableResolver(nombre -> {
            String ref = nombre.getLocalPart();
            int punto = ref.indexOf('.');
            String variable = punto < 0 ? ref : ref.substring(0, punto);
            String parte = punto < 0 ? null : ref.substring(punto + 1);
            return variables.apply(variable, parte);
        });
        try {
            Node contexto = nodoContexto != null ? nodoContexto : Xml.nuevoDocumento();
            XPathEvaluationResult<?> r = xpath.evaluateExpression(expresion.trim(), contexto, XPathEvaluationResult.class);
            return switch (r.type()) {
                case NODE -> r.value();
                case NODESET -> {
                    XPathNodes nodos = (XPathNodes) r.value();
                    yield nodos.size() == 0 ? null : nodos.get(0);
                }
                case NUMBER -> numero((Number) r.value());
                default -> r.value();
            };
        } catch (FaultBpel f) {
            throw f;
        } catch (Exception e) {
            Throwable causa = e.getCause() instanceof FaultBpel f ? f : e;
            if (causa instanceof FaultBpel f) {
                throw f;
            }
            throw FaultBpel.subLanguageExecutionFault("Error en la expresión «" + expresion.trim() + "»: " + e.getMessage());
        }
    }

    public static String comoTexto(Object valor) {
        if (valor == null) {
            return "";
        }
        if (valor instanceof Node n) {
            return n.getTextContent();
        }
        return String.valueOf(valor);
    }

    public static boolean comoBooleano(Object valor) {
        if (valor instanceof Boolean b) {
            return b;
        }
        if (valor instanceof Number n) {
            return n.doubleValue() != 0;
        }
        return valor != null && !comoTexto(valor).isEmpty();
    }

    /** 620.0 → "620"; 12.5 → "12.5" */
    private static String numero(Number n) {
        double d = n.doubleValue();
        if (d == Math.rint(d) && !Double.isInfinite(d)) {
            return String.valueOf((long) d);
        }
        return String.valueOf(d);
    }

    private record ContextoNamespaces(Element elemento) implements NamespaceContext {
        @Override
        public String getNamespaceURI(String prefijo) {
            String ns = elemento.lookupNamespaceURI(prefijo == null || prefijo.isEmpty() ? null : prefijo);
            return ns == null ? XMLConstants.NULL_NS_URI : ns;
        }

        @Override
        public String getPrefix(String namespaceURI) {
            return elemento.lookupPrefix(namespaceURI);
        }

        @Override
        public Iterator<String> getPrefixes(String namespaceURI) {
            String p = getPrefix(namespaceURI);
            return p == null ? java.util.Collections.emptyIterator() : java.util.List.of(p).iterator();
        }
    }
}
