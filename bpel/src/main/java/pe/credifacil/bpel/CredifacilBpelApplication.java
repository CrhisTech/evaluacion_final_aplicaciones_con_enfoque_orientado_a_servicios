package pe.credifacil.bpel;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Motor BPEL de CrediFácil (puerto 8083).
 * Ejecuta proceso/ProcesoPrestamo.bpel: lo publica como servicio SOAP en /ws/proceso
 * y orquesta los servicios SOAP (8081) y la API REST (8082).
 * Traza de la ejecución (JSON): GET http://localhost:8083/api/instancias
 */
@SpringBootApplication
public class CredifacilBpelApplication {

    public static void main(String[] args) {
        SpringApplication.run(CredifacilBpelApplication.class, args);
    }
}
