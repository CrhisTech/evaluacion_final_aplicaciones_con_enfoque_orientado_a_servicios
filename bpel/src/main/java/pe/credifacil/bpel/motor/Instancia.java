package pe.credifacil.bpel.motor;

import org.w3c.dom.Element;

import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Una ejecución del proceso. Guarda sus variables (mensajes WSDL, una entrada por parte),
 * el valor de correlación y un buzón por operación para los mensajes que llegan mientras corre.
 */
public class Instancia {

    private final long id;
    private final Map<String, Map<String, Element>> variables = new ConcurrentHashMap<>();
    private final Map<String, BlockingQueue<Element>> buzones = new ConcurrentHashMap<>();
    private final Map<String, CompletableFuture<Element>> respuestasPendientes = new ConcurrentHashMap<>();
    private final Map<String, String> correlaciones = new ConcurrentHashMap<>();
    private final AtomicInteger orden = new AtomicInteger(0);

    public Instancia(long id) {
        this.id = id;
    }

    public long getId() { return id; }

    // ---------- variables ----------

    public Element parte(String variable, String parte) {
        Map<String, Element> partes = variables.get(variable);
        if (partes == null || partes.isEmpty()) {
            throw FaultBpel.estandar("uninitializedVariable", "La variable " + variable + " aún no tiene valor");
        }
        if (parte == null) {
            return partes.values().iterator().next();
        }
        Element e = partes.get(parte);
        if (e == null) {
            throw FaultBpel.estandar("uninitializedVariable", "La parte " + parte + " de " + variable + " aún no tiene valor");
        }
        return e;
    }

    public void asignarParte(String variable, String parte, Element valor) {
        variables.computeIfAbsent(variable, k -> new ConcurrentHashMap<>()).put(parte, Xml.copiaIndependiente(valor));
    }

    // ---------- mensajes entrantes ----------

    public BlockingQueue<Element> buzon(String operacion) {
        return buzones.computeIfAbsent(operacion, k -> new LinkedBlockingQueue<>());
    }

    public void entregar(String operacion, Element mensaje) {
        buzon(operacion).add(mensaje);
    }

    /** Para operaciones request-response: quien llamó espera aquí el &lt;reply&gt;. */
    public CompletableFuture<Element> respuestaPendiente(String operacion) {
        return respuestasPendientes.computeIfAbsent(operacion, k -> new CompletableFuture<>());
    }

    public void cancelarRespuestas(Throwable causa) {
        respuestasPendientes.values().forEach(f -> f.completeExceptionally(causa));
    }

    // ---------- correlación ----------

    public Map<String, String> getCorrelaciones() { return correlaciones; }

    public int siguienteOrden() {
        return orden.incrementAndGet();
    }
}
