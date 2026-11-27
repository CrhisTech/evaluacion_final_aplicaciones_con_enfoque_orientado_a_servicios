package pe.credifacil.bpel.motor;

import javax.xml.namespace.QName;

/** Fault de BPEL: lo captura un &lt;catch&gt;/&lt;catchAll&gt; del &lt;scope&gt; más cercano o hace fallar la instancia. */
public class FaultBpel extends RuntimeException {

    private final QName nombre;

    public FaultBpel(QName nombre, String mensaje) {
        super(mensaje);
        this.nombre = nombre;
    }

    public QName getNombre() { return nombre; }

    /** Fault estándar de BPEL 2.0 */
    public static FaultBpel estandar(String local, String mensaje) {
        return new FaultBpel(new QName(Xml.BPEL_NS, local), mensaje);
    }

    public static FaultBpel selectionFailure(String mensaje) {
        return estandar("selectionFailure", mensaje);
    }

    public static FaultBpel subLanguageExecutionFault(String mensaje) {
        return estandar("subLanguageExecutionFault", mensaje);
    }

    /** El servicio invocado devolvió un SOAP Fault o un error HTTP, o no respondió. */
    public static FaultBpel invocacion(String mensaje) {
        return new FaultBpel(new QName("http://credifacil.pe/bpel/motor", "invocacionFallida"), mensaje);
    }
}
