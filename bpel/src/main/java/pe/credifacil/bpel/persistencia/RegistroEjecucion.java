package pe.credifacil.bpel.persistencia;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Traza de ejecución del motor BPEL, guardada en memoria (se borra al reiniciar el motor).
 * Registra cada instancia del proceso y cada actividad que ejecuta, para consultarlas
 * desde Postman con GET /api/instancias y GET /api/instancias/{id}/actividades.
 */
@Component
public class RegistroEjecucion {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final int MAXIMO_INSTANCIAS = 50;

    private final Map<Long, Map<String, Object>> instancias = new LinkedHashMap<>();
    private final Map<Long, List<Map<String, Object>>> actividadesPorInstancia = new LinkedHashMap<>();
    private final Map<Long, Map<String, Object>> actividades = new LinkedHashMap<>();
    private final AtomicLong secuenciaInstancia = new AtomicLong(0);
    private final AtomicLong secuenciaActividad = new AtomicLong(0);

    private static LocalDateTime ahora() {
        return LocalDateTime.now(LIMA).withNano(0);
    }

    // ---------------------------------------------------------------- instancias

    public synchronized long crearInstancia(String proceso) {
        long id = secuenciaInstancia.incrementAndGet();
        Map<String, Object> i = new LinkedHashMap<>();
        i.put("idInstancia", id);
        i.put("proceso", proceso);
        i.put("idSolicitud", null);
        i.put("estado", "EN_EJECUCION");
        i.put("actividadActual", null);
        i.put("mensajeError", null);
        i.put("fechaInicio", ahora());
        i.put("fechaFin", null);
        instancias.put(id, i);
        actividadesPorInstancia.put(id, new ArrayList<>());
        return id;
    }

    public synchronized void asignarCorrelacion(long idInstancia, String valor) {
        instancias.get(idInstancia).put("idSolicitud", valor);
    }

    public synchronized void marcarEstado(long idInstancia, String estado, String actividadActual) {
        Map<String, Object> i = instancias.get(idInstancia);
        i.put("estado", estado);
        i.put("actividadActual", actividadActual);
    }

    public synchronized void finalizar(long idInstancia, String estado, String mensajeError) {
        Map<String, Object> i = instancias.get(idInstancia);
        i.put("estado", estado);
        i.put("actividadActual", null);
        i.put("mensajeError", mensajeError);
        i.put("fechaFin", ahora());
    }

    /** Las más recientes primero (como máximo 50). */
    public synchronized List<Map<String, Object>> listarInstancias() {
        return instancias.values().stream()
                .sorted(Comparator.comparing((Map<String, Object> i) -> (Long) i.get("idInstancia")).reversed())
                .limit(MAXIMO_INSTANCIAS)
                .map(LinkedHashMap::new)
                .map(m -> (Map<String, Object>) m)
                .toList();
    }

    // ---------------------------------------------------------------- actividades

    public synchronized long iniciarActividad(long idInstancia, int orden, String tipo, String nombre, String partnerLink,
                                              String operacion, String binding) {
        long id = secuenciaActividad.incrementAndGet();
        Map<String, Object> a = new LinkedHashMap<>();
        a.put("idActividad", id);
        a.put("orden", orden);
        a.put("tipo", tipo);
        a.put("nombre", nombre);
        a.put("partnerLink", partnerLink);
        a.put("operacion", operacion);
        a.put("binding", binding);
        a.put("estado", "EN_CURSO");
        a.put("detalle", null);
        a.put("entrada", null);
        a.put("salida", null);
        a.put("fechaInicio", ahora());
        a.put("duracionMs", null);
        actividades.put(id, a);
        actividadesPorInstancia.get(idInstancia).add(a);
        return id;
    }

    public synchronized void marcarActividadEsperando(long idActividad) {
        actividades.get(idActividad).put("estado", "ESPERANDO");
    }

    public synchronized void cerrarActividad(long idActividad, String estado, String detalle, String entrada, String salida,
                                             long ms) {
        Map<String, Object> a = actividades.get(idActividad);
        a.put("estado", estado);
        a.put("detalle", detalle);
        a.put("entrada", entrada);
        a.put("salida", salida);
        a.put("duracionMs", ms);
    }

    /** Actividades de la instancia en el orden en que se ejecutaron. */
    public synchronized List<Map<String, Object>> listarActividades(long idInstancia) {
        return actividadesPorInstancia.getOrDefault(idInstancia, List.of()).stream()
                .sorted(Comparator.comparing(a -> (Integer) a.get("orden")))
                .map(a -> (Map<String, Object>) new LinkedHashMap<>(a))
                .toList();
    }
}
