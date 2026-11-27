package pe.credifacil.bpel.motor;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.w3c.dom.Element;
import pe.credifacil.bpel.persistencia.RegistroEjecucion;

import javax.xml.namespace.QName;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

/**
 * Motor BPEL: despliega ProcesoPrestamo.bpel al arrancar, crea una instancia por cada solicitud
 * y enruta los mensajes que llegan a la instancia correcta usando la correlación.
 */
@Component
public class Motor {

    private static final Logger log = LoggerFactory.getLogger(Motor.class);

    private final RegistroEjecucion registro;
    private final Environment entorno;
    private final long pausaMs;
    private final long timeoutReplyMs;

    private final CatalogoWsdl catalogo = new CatalogoWsdl();
    private final InvocadorServicios invocador = new InvocadorServicios();
    private final Map<String, Instancia> activasPorCorrelacion = new ConcurrentHashMap<>();
    private Despliegue despliegue;
    private DefinicionProceso definicion;
    private QName portTypePropio;
    private Element receiveInicial;
    private Map<QName, String> operacionPorElemento;

    public Motor(RegistroEjecucion registro, Environment entorno,
                 @Value("${credifacil.bpel.pausa-ms:0}") long pausaMs,
                 @Value("${credifacil.bpel.timeout-reply-ms:15000}") long timeoutReplyMs) {
        this.registro = registro;
        this.entorno = entorno;
        this.pausaMs = pausaMs;
        this.timeoutReplyMs = timeoutReplyMs;
    }

    // ===================================================================== despliegue

    @PostConstruct
    void desplegar() throws IOException {
        var resolver = new PathMatchingResourcePatternResolver();
        for (Resource wsdl : resolver.getResources("classpath:proceso/wsdl/*.wsdl")) {
            catalogo.cargar(wsdl.getFilename(), wsdl.getInputStream());
        }
        despliegue = new Despliegue(resolver.getResource("classpath:proceso/deploy.xml").getInputStream(),
                entorno::resolveRequiredPlaceholders);
        Resource bpel = resolver.getResource("classpath:proceso/" + despliegue.getArchivoProceso());
        String texto = bpel.getContentAsString(StandardCharsets.UTF_8);
        definicion = new DefinicionProceso(texto, bpel.getInputStream());

        DefinicionProceso.PartnerLink cliente = definicion.partnerLink("cliente");
        portTypePropio = catalogo.portTypeDelRol(cliente.tipo(), cliente.miRol());
        operacionPorElemento = catalogo.operaciones(portTypePropio).values().stream().collect(Collectors.toMap(
                op -> catalogo.parteUnica(op.mensajeEntrada()).elemento(), CatalogoWsdl.Operacion::nombre));
        receiveInicial = definicion.receiveInicial();

        // Valida que cada partnerLink invocado tenga destino en deploy.xml
        definicion.getPartnerLinks().values().stream()
                .filter(pl -> pl.rolPartner() != null)
                .forEach(pl -> despliegue.destino(pl.nombre()));

        log.info("Proceso {} desplegado. Operaciones: {}. Partners: {}", definicion.getNombre(),
                operacionPorElemento.values(), despliegue.getDestinos().keySet());
    }

    // ===================================================================== mensajes entrantes

    /** Respuesta del motor a un mensaje SOAP: el &lt;reply&gt; (si la operación lo tiene) o null si es one-way. */
    public Element recibir(Element payload) {
        QName elemento = Xml.qname(payload);
        String operacion = operacionPorElemento.get(elemento);
        if (operacion == null) {
            throw FaultBpel.estandar("invalidRequest", "El proceso no tiene una operación para el mensaje " + elemento);
        }
        CatalogoWsdl.Operacion op = catalogo.operacion(portTypePropio, operacion);

        if (operacion.equals(receiveInicial.getAttribute("operation"))) {
            return crearInstancia(operacion, op, payload);
        }

        // Mensaje para una instancia que ya existe: se busca por correlación
        String valor = valorCorrelacionDeMensaje(op.mensajeEntrada(), payload);
        Instancia instancia = activasPorCorrelacion.get(valor);
        if (instancia == null) {
            throw FaultBpel.estandar("correlationViolation",
                    "No hay una instancia activa del proceso para idSolicitud = " + valor);
        }
        log.info("Mensaje {} correlacionado con la instancia {} (idSolicitud = {})", operacion, instancia.getId(), valor);
        instancia.entregar(operacion, Xml.copiaIndependiente(payload));
        return null;
    }

    private Element crearInstancia(String operacion, CatalogoWsdl.Operacion op, Element payload) {
        long id = registro.crearInstancia(definicion.getNombre());
        Instancia instancia = new Instancia(id);
        instancia.entregar(operacion, Xml.copiaIndependiente(payload));
        var respuesta = op.mensajeSalida() != null ? instancia.respuestaPendiente(operacion) : null;
        log.info("Nueva instancia {} del proceso {}", id, definicion.getNombre());

        Thread.ofVirtual().name("bpel-instancia-" + id).start(() -> ejecutarInstancia(instancia));

        if (respuesta == null) {
            return null;
        }
        try {
            return respuesta.get(timeoutReplyMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            throw FaultBpel.estandar("timeout", "El proceso no respondió " + operacion + " a tiempo");
        } catch (Exception e) {
            Throwable causa = e.getCause() != null ? e.getCause() : e;
            throw causa instanceof FaultBpel f ? f : FaultBpel.estandar("processFault", causa.getMessage());
        }
    }

    private void ejecutarInstancia(Instancia instancia) {
        Ejecutor ejecutor = new Ejecutor(this, instancia, registro, pausaMs);
        try {
            ejecutor.ejecutar(definicion.getActividadPrincipal());
            registro.finalizar(instancia.getId(), "COMPLETADA", null);
            log.info("[instancia {}] COMPLETADA", instancia.getId());
        } catch (SalidaProceso salida) {
            registro.finalizar(instancia.getId(), "TERMINADA", null);
            log.info("[instancia {}] TERMINADA por <exit> en {}", instancia.getId(), salida.getActividad());
        } catch (FaultBpel f) {
            registro.finalizar(instancia.getId(), "FALLIDA", f.getNombre().getLocalPart() + ": " + f.getMessage());
            log.warn("[instancia {}] FALLIDA: {}", instancia.getId(), f.getMessage());
            instancia.cancelarRespuestas(f);
        } catch (RuntimeException e) {
            registro.finalizar(instancia.getId(), "FALLIDA", e.toString());
            log.error("[instancia {}] error inesperado", instancia.getId(), e);
            instancia.cancelarRespuestas(e);
        } finally {
            instancia.getCorrelaciones().values().forEach(activasPorCorrelacion::remove);
            instancia.cancelarRespuestas(FaultBpel.estandar("missingReply", "La instancia terminó sin responder"));
        }
    }

    // ===================================================================== correlación

    void registrarCorrelacion(Instancia instancia, String valor) {
        Instancia previa = activasPorCorrelacion.putIfAbsent(valor, instancia);
        if (previa != null && previa != instancia) {
            throw FaultBpel.estandar("correlationViolation",
                    "Ya existe la instancia " + previa.getId() + " para idSolicitud = " + valor);
        }
    }

    /** Valor de un correlationSet en un mensaje, usando los propertyAlias del WSDL. */
    String valorCorrelacion(String correlationSet, QName mensaje, Element parte) {
        return definicion.propiedades(correlationSet).stream()
                .map(propiedad -> {
                    CatalogoWsdl.Alias alias = catalogo.alias(propiedad, mensaje);
                    return EvaluadorXPath.comoTexto(
                            EvaluadorXPath.evaluar(alias.consulta(), alias.contexto(), parte, (v, p) -> null)).trim();
                })
                .collect(Collectors.joining("|"));
    }

    private String valorCorrelacionDeMensaje(QName mensaje, Element payload) {
        // El proceso tiene un único correlationSet (csSolicitud), como pide la guía
        String set = definicion.getRaiz().getElementsByTagNameNS(Xml.BPEL_NS, "correlationSet").item(0)
                .getAttributes().getNamedItem("name").getNodeValue();
        return valorCorrelacion(set, mensaje, payload);
    }

    // ===================================================================== consultas para el ejecutor

    QName mensajeEntradaPropio(String operacion) {
        return catalogo.operacion(portTypePropio, operacion).mensajeEntrada();
    }

    CatalogoWsdl.Operacion operacionPartner(String partnerLink, String operacion) {
        DefinicionProceso.PartnerLink pl = definicion.partnerLink(partnerLink);
        return catalogo.operacion(catalogo.portTypeDelRol(pl.tipo(), pl.rolPartner()), operacion);
    }

    public CatalogoWsdl getCatalogo() { return catalogo; }
    public DefinicionProceso getDefinicion() { return definicion; }
    public Despliegue getDespliegue() { return despliegue; }
    InvocadorServicios getInvocador() { return invocador; }
}
