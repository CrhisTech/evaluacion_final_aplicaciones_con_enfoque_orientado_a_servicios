package pe.credifacil.bpel.motor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import pe.credifacil.bpel.persistencia.RegistroEjecucion;

import javax.xml.namespace.QName;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Intérprete de las actividades WS-BPEL 2.0 que usa el proceso:
 * sequence, receive, reply, assign, invoke, if/elseif/else, flow, scope (faultHandlers), exit y empty.
 * Cada actividad que se ejecuta queda registrada en la tabla bpel_actividad.
 */
public class Ejecutor {

    private static final Logger log = LoggerFactory.getLogger(Ejecutor.class);
    private static final List<String> NO_ACTIVIDADES = List.of("targets", "sources", "correlations", "condition",
            "faultHandlers", "documentation");

    private final Motor motor;
    private final Instancia instancia;
    private final RegistroEjecucion registro;
    private final long pausaMs;

    public Ejecutor(Motor motor, Instancia instancia, RegistroEjecucion registro, long pausaMs) {
        this.motor = motor;
        this.instancia = instancia;
        this.registro = registro;
        this.pausaMs = pausaMs;
    }

    public void ejecutar(Element actividad) {
        switch (actividad.getLocalName()) {
            case "sequence" -> actividadesHijas(actividad).forEach(this::ejecutar);
            case "receive" -> receive(actividad);
            case "reply" -> reply(actividad);
            case "assign" -> assign(actividad);
            case "invoke" -> invoke(actividad);
            case "if" -> si(actividad);
            case "flow" -> flow(actividad);
            case "scope" -> scope(actividad);
            case "exit" -> exit(actividad);
            case "empty" -> { }
            default -> throw FaultBpel.estandar("unsupportedActivity",
                    "Actividad <" + actividad.getLocalName() + "> no soportada por este motor");
        }
    }

    // ================================================================= receive

    private void receive(Element act) {
        String nombre = act.getAttribute("name");
        String partnerLink = act.getAttribute("partnerLink");
        String operacion = act.getAttribute("operation");
        String variable = act.getAttribute("variable");
        long id = iniciar("receive", nombre, partnerLink, operacion, "SOAP");
        long inicio = System.currentTimeMillis();

        var buzon = instancia.buzon(operacion);
        Element mensaje = buzon.poll();
        if (mensaje == null) {
            registro.marcarActividadEsperando(id);
            registro.marcarEstado(instancia.getId(), "ESPERANDO", nombre);
            log.info("[instancia {}] {} espera el mensaje {}", instancia.getId(), nombre, operacion);
            try {
                mensaje = buzon.take();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw FaultBpel.estandar("interrupted", "La instancia fue interrumpida mientras esperaba " + operacion);
            }
            registro.marcarEstado(instancia.getId(), "EN_EJECUCION", nombre);
        }

        QName mensajeWsdl = motor.mensajeEntradaPropio(operacion);
        String parte = motor.getCatalogo().parteUnica(mensajeWsdl).nombre();
        instancia.asignarParte(variable, parte, mensaje);

        StringBuilder detalle = new StringBuilder("Mensaje recibido en $" + variable + "." + parte);
        Element correlations = Xml.hijo(act, Xml.BPEL_NS, "correlations");
        if (correlations != null) {
            for (Element c : Xml.hijos(correlations, Xml.BPEL_NS, "correlation")) {
                String set = c.getAttribute("set");
                String valor = motor.valorCorrelacion(set, mensajeWsdl, instancia.parte(variable, parte));
                if ("yes".equals(c.getAttribute("initiate"))) {
                    instancia.getCorrelaciones().put(set, valor);
                    motor.registrarCorrelacion(instancia, valor);
                    registro.asignarCorrelacion(instancia.getId(), valor);
                    detalle.append(" · inicia correlación ").append(set).append(" = ").append(valor);
                } else {
                    detalle.append(" · correlación ").append(set).append(" = ").append(valor);
                }
            }
        }
        cerrar(id, "COMPLETADA", detalle.toString(), Xml.serializar(mensaje), null, inicio);
    }

    // ================================================================= reply

    private void reply(Element act) {
        String nombre = act.getAttribute("name");
        String operacion = act.getAttribute("operation");
        String variable = act.getAttribute("variable");
        long id = iniciar("reply", nombre, act.getAttribute("partnerLink"), operacion, "SOAP");
        long inicio = System.currentTimeMillis();
        Element respuesta = instancia.parte(variable, null);
        instancia.respuestaPendiente(operacion).complete(Xml.copiaIndependiente(respuesta));
        cerrar(id, "COMPLETADA", "Respuesta enviada a quien llamó " + operacion, null, Xml.serializar(respuesta), inicio);
    }

    // ================================================================= assign

    private void assign(Element act) {
        String nombre = act.getAttribute("name");
        long id = iniciar("assign", nombre, null, null, null);
        long inicio = System.currentTimeMillis();
        List<String> lineas = new ArrayList<>();
        for (Element copy : Xml.hijos(act, Xml.BPEL_NS, "copy")) {
            lineas.add(copy(Xml.hijo(copy, Xml.BPEL_NS, "from"), Xml.hijo(copy, Xml.BPEL_NS, "to")));
        }
        cerrar(id, "COMPLETADA", lineas.size() + " copia(s)", null, String.join("\n", lineas), inicio);
    }

    private String copy(Element from, Element to) {
        // ---------- origen ----------
        Object valor;
        String origen;
        Element literal = Xml.hijo(from, Xml.BPEL_NS, "literal");
        if (literal != null) {
            Element elemento = Xml.hijos(literal).stream().findFirst().orElse(null);
            valor = elemento != null ? elemento : literal.getTextContent();
            origen = "literal";
        } else if (from.hasAttribute("variable")) {
            valor = instancia.parte(from.getAttribute("variable"), vacioANull(from.getAttribute("part")));
            origen = "$" + from.getAttribute("variable");
        } else {
            origen = from.getTextContent().trim();
            valor = EvaluadorXPath.evaluar(origen, from, null, instancia::parte);
        }

        // ---------- destino ----------
        if (to.hasAttribute("variable")) {
            String variable = to.getAttribute("variable");
            String parte = vacioANull(to.getAttribute("part"));
            if (!(valor instanceof Element e)) {
                throw FaultBpel.estandar("mismatchedAssignmentFailure",
                        "Solo se puede copiar un elemento completo a la variable " + variable);
            }
            if (parte == null) {
                parte = motor.getCatalogo().parteUnica(motor.getDefinicion().tipoVariable(variable)).nombre();
            }
            instancia.asignarParte(variable, parte, e);
            return "$" + variable + "." + parte + " ← " + origen;
        }

        String destino = to.getTextContent().trim();
        Object nodo = EvaluadorXPath.evaluar(destino, to, null, instancia::parte);
        if (!(nodo instanceof Node n)) {
            throw FaultBpel.selectionFailure("El destino «" + destino + "» no existe; inicialízalo antes con un <literal>");
        }
        String texto = EvaluadorXPath.comoTexto(valor);
        n.setTextContent(texto);
        return destino + " ← '" + recortar(texto, 120) + "'";
    }

    // ================================================================= invoke

    private void invoke(Element act) {
        String nombre = act.getAttribute("name");
        String partnerLink = act.getAttribute("partnerLink");
        String operacion = act.getAttribute("operation");
        Despliegue.Destino destino = motor.getDespliegue().destino(partnerLink);
        long id = iniciar("invoke", nombre, partnerLink, operacion, destino.binding().name());
        long inicio = System.currentTimeMillis();

        CatalogoWsdl.Operacion op = motor.operacionPartner(partnerLink, operacion);
        Element entrada = instancia.parte(act.getAttribute("inputVariable"), null);
        InvocadorServicios.Resultado r;
        try {
            if (destino.binding() == Despliegue.Binding.SOAP) {
                r = motor.getInvocador().soap(destino.endpoint(), entrada);
            } else {
                Despliegue.OperacionRest rest = destino.operaciones().get(operacion);
                QName elementoSalida = motor.getCatalogo().parteUnica(op.mensajeSalida()).elemento();
                r = motor.getInvocador().rest(destino.endpoint(), rest, entrada, elementoSalida);
            }
        } catch (FaultBpel f) {
            cerrar(id, "FALLIDA", f.getMessage(), Xml.serializar(entrada), null, inicio);
            throw f;
        }

        String salida = act.getAttribute("outputVariable");
        if (!salida.isEmpty() && op.mensajeSalida() != null) {
            String parte = motor.getCatalogo().parteUnica(op.mensajeSalida()).nombre();
            instancia.asignarParte(salida, parte, r.respuesta());
        }
        cerrar(id, "COMPLETADA", r.destino(), r.peticion(), r.respuestaTexto(), inicio);
    }

    // ================================================================= if

    private void si(Element act) {
        String nombre = act.getAttribute("name");
        long id = iniciar("if", nombre, null, null, null);
        long inicio = System.currentTimeMillis();

        Element elegida = null;
        String detalle = null;
        Element condicion = Xml.hijo(act, Xml.BPEL_NS, "condition");
        if (cumple(condicion)) {
            elegida = actividadesHijas(act).get(0);
            detalle = "Verdadera: " + condicion.getTextContent().trim();
        } else {
            for (Element elseif : Xml.hijos(act, Xml.BPEL_NS, "elseif")) {
                Element c = Xml.hijo(elseif, Xml.BPEL_NS, "condition");
                if (cumple(c)) {
                    elegida = actividadesHijas(elseif).get(0);
                    detalle = "Verdadera (elseif): " + c.getTextContent().trim();
                    break;
                }
            }
            if (elegida == null) {
                Element sino = Xml.hijo(act, Xml.BPEL_NS, "else");
                if (sino != null) {
                    elegida = actividadesHijas(sino).get(0);
                    detalle = "Ninguna condición se cumplió → rama else";
                } else {
                    detalle = "Falsa: " + condicion.getTextContent().trim() + " → continúa el flujo";
                }
            }
        }
        String rama = elegida == null ? "(sin rama)" : elegida.getAttribute("name");
        cerrar(id, "COMPLETADA", detalle, null, "Rama elegida: " + rama, inicio);
        if (elegida != null) {
            ejecutar(elegida);
        }
    }

    private boolean cumple(Element condicion) {
        return EvaluadorXPath.comoBooleano(
                EvaluadorXPath.evaluar(condicion.getTextContent(), condicion, null, instancia::parte));
    }

    // ================================================================= flow

    private void flow(Element act) {
        String nombre = act.getAttribute("name");
        List<Element> ramas = actividadesHijas(act);
        long id = iniciar("flow", nombre, null, null, null);
        long inicio = System.currentTimeMillis();
        log.info("[instancia {}] {}: {} ramas en paralelo", instancia.getId(), nombre, ramas.size());

        RuntimeException error = null;
        try (ExecutorService hilos = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<?>> tareas = new ArrayList<>();
            for (Element rama : ramas) {
                tareas.add(hilos.submit(() -> ejecutar(rama)));
            }
            for (Future<?> t : tareas) {
                try {
                    t.get();
                } catch (Exception e) {
                    Throwable causa = e.getCause() != null ? e.getCause() : e;
                    if (error == null) {
                        error = causa instanceof RuntimeException re ? re : new IllegalStateException(causa);
                    }
                }
            }
        }
        String nombresRamas = String.join(", ", ramas.stream().map(r -> r.getAttribute("name")).toList());
        if (error != null) {
            cerrar(id, "FALLIDA", "Una rama falló: " + error.getMessage(), null, null, inicio);
            throw error;
        }
        cerrar(id, "COMPLETADA", ramas.size() + " ramas ejecutadas en paralelo: " + nombresRamas, null, null, inicio);
    }

    // ================================================================= scope + faultHandlers

    private void scope(Element act) {
        Element cuerpo = actividadesHijas(act).get(0);
        try {
            ejecutar(cuerpo);
        } catch (FaultBpel f) {
            Element manejadores = Xml.hijo(act, Xml.BPEL_NS, "faultHandlers");
            Element manejador = null;
            if (manejadores != null) {
                for (Element c : Xml.hijos(manejadores, Xml.BPEL_NS, "catch")) {
                    if (f.getNombre().equals(Xml.qname(c, c.getAttribute("faultName")))) {
                        manejador = c;
                        break;
                    }
                }
                if (manejador == null) {
                    manejador = Xml.hijo(manejadores, Xml.BPEL_NS, "catchAll");
                }
            }
            if (manejador == null) {
                throw f;
            }
            long id = iniciar("catch", act.getAttribute("name"), null, null, null);
            cerrar(id, "COMPLETADA", "Fault capturado en el scope: " + f.getNombre().getLocalPart(), f.getMessage(),
                    "Se ejecuta el manejador " + manejador.getLocalName(), System.currentTimeMillis());
            actividadesHijas(manejador).forEach(this::ejecutar);
        }
    }

    // ================================================================= exit

    private void exit(Element act) {
        String nombre = act.getAttribute("name");
        long id = iniciar("exit", nombre, null, null, null);
        cerrar(id, "COMPLETADA", "Fin de la instancia", null, null, System.currentTimeMillis());
        throw new SalidaProceso(nombre);
    }

    // ================================================================= utilidades

    private List<Element> actividadesHijas(Element padre) {
        return Xml.hijos(padre).stream()
                .filter(e -> Xml.BPEL_NS.equals(e.getNamespaceURI()))
                .filter(e -> !NO_ACTIVIDADES.contains(e.getLocalName()))
                .filter(e -> !"elseif".equals(e.getLocalName()) && !"else".equals(e.getLocalName()))
                .toList();
    }

    private long iniciar(String tipo, String nombre, String partnerLink, String operacion, String binding) {
        registro.marcarEstado(instancia.getId(), "EN_EJECUCION", nombre);
        log.info("[instancia {}] <{}> {}{}", instancia.getId(), tipo, nombre,
                partnerLink == null ? "" : " → " + partnerLink + "." + operacion);
        return registro.iniciarActividad(instancia.getId(), instancia.siguienteOrden(), tipo, nombre,
                partnerLink, operacion, binding);
    }

    private void cerrar(long id, String estado, String detalle, String entrada, String salida, long inicio) {
        registro.cerrarActividad(id, estado, detalle, entrada, salida, System.currentTimeMillis() - inicio);
        if (pausaMs > 0) {
            try {
                Thread.sleep(pausaMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static String vacioANull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    private static String recortar(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
