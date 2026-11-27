package pe.credifacil.bpel.motor;

/** Señal de la actividad &lt;exit&gt;: termina la instancia de inmediato. */
public class SalidaProceso extends RuntimeException {

    private final String actividad;

    public SalidaProceso(String actividad) {
        super("exit en " + actividad, null, false, false);
        this.actividad = actividad;
    }

    public String getActividad() { return actividad; }
}
