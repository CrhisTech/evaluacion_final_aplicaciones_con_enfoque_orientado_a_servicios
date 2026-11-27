package pe.credifacil.bpel.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.w3c.dom.Element;
import pe.credifacil.bpel.motor.Motor;
import pe.credifacil.bpel.motor.Xml;
import pe.credifacil.bpel.persistencia.RegistroEjecucion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Consulta de la orquestación en JSON (para Postman):
 *   GET /api/instancias                     → instancias del proceso y su estado
 *   GET /api/instancias/{id}/actividades    → traza: cada actividad BPEL, el servicio que llamó y los mensajes
 *   GET /api/proceso                        → estructura del .bpel, partners y código fuente
 */
@RestController
@RequestMapping("/api")
public class TrazaController {

    private static final List<String> ESTRUCTURALES = List.of("sequence", "flow", "scope", "if", "elseif", "else",
            "catchAll", "catch", "faultHandlers");
    private static final List<String> OMITIR = List.of("condition", "correlations", "targets", "sources", "literal",
            "copy", "documentation");

    private final Motor motor;
    private final RegistroEjecucion registro;

    public TrazaController(Motor motor, RegistroEjecucion registro) {
        this.motor = motor;
        this.registro = registro;
    }

    @GetMapping("/proceso")
    public Map<String, Object> proceso() {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("nombre", motor.getDefinicion().getNombre());
        r.put("partners", motor.getDespliegue().getDestinos().values().stream()
                .map(d -> Map.of("partnerLink", d.partnerLink(), "binding", d.binding().name(), "endpoint", d.endpoint()))
                .toList());
        r.put("estructura", nodo(motor.getDefinicion().getActividadPrincipal()));
        r.put("bpel", motor.getDefinicion().getTexto());
        return r;
    }

    @GetMapping("/instancias")
    public List<Map<String, Object>> instancias() {
        return registro.listarInstancias();
    }

    @GetMapping("/instancias/{id}/actividades")
    public List<Map<String, Object>> actividades(@PathVariable long id) {
        return registro.listarActividades(id);
    }

    private Map<String, Object> nodo(Element e) {
        Map<String, Object> n = new LinkedHashMap<>();
        String tipo = e.getLocalName();
        n.put("tipo", tipo);
        n.put("nombre", e.getAttribute("name"));
        switch (tipo) {
            case "invoke", "receive", "reply" -> {
                String pl = e.getAttribute("partnerLink");
                String detalle = pl + "." + e.getAttribute("operation");
                if ("invoke".equals(tipo)) {
                    detalle += " · " + motor.getDespliegue().destino(pl).binding();
                }
                n.put("detalle", detalle);
            }
            case "if", "elseif" -> {
                Element c = Xml.hijo(e, Xml.BPEL_NS, "condition");
                n.put("detalle", c == null ? "" : c.getTextContent().trim());
            }
            default -> { }
        }
        if (ESTRUCTURALES.contains(tipo)) {
            List<Map<String, Object>> hijos = new ArrayList<>();
            for (Element h : Xml.hijos(e)) {
                if (Xml.BPEL_NS.equals(h.getNamespaceURI()) && !OMITIR.contains(h.getLocalName())) {
                    if ("faultHandlers".equals(h.getLocalName())) {
                        Xml.hijos(h).forEach(c -> hijos.add(nodo(c)));
                    } else {
                        hijos.add(nodo(h));
                    }
                }
            }
            n.put("hijos", hijos);
        }
        return n;
    }
}
