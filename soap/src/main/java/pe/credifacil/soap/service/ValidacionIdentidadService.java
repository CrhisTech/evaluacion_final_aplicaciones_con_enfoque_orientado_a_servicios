package pe.credifacil.soap.service;

import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.time.LocalDate;
import java.util.Map;

/** Simula el padrón de RENIEC. Solo conoce los DNI cargados abajo. */
@Service
public class ValidacionIdentidadService {

    public record Persona(String nombres, String apellidos, LocalDate fechaNacimiento) { }

    public record Resultado(boolean identidadValida, String nombreCompleto, String mensaje) { }

    private static final Map<String, Persona> PADRON = Map.of(
            "45678912", new Persona("Juan Carlos", "Pérez García", LocalDate.of(1990, 5, 14)),
            "71234567", new Persona("María Elena", "López Torres", LocalDate.of(1995, 11, 2)),
            "40123456", new Persona("Carlos Alberto", "Ramírez Soto", LocalDate.of(1985, 3, 20)),
            "47896541", new Persona("Ana Lucía", "Quispe Mamani", LocalDate.of(1992, 7, 8)),
            "43219876", new Persona("Pedro José", "Huamán Rojas", LocalDate.of(1978, 1, 30)),
            // Sin historial en la central de riesgos: sirve para la demo de aprobación automática del BPEL
            "41526374", new Persona("Rosa María", "Flores Díaz", LocalDate.of(1993, 4, 12)));

    public Resultado validar(String dni, String nombres, String apellidos, LocalDate fechaNacimiento) {
        Persona persona = PADRON.get(dni);
        if (persona == null) {
            return new Resultado(false, null, "El DNI " + dni + " no existe en RENIEC");
        }
        String nombreCompleto = persona.nombres() + " " + persona.apellidos();
        boolean coincide = normalizar(persona.nombres()).equals(normalizar(nombres))
                && normalizar(persona.apellidos()).equals(normalizar(apellidos))
                && persona.fechaNacimiento().equals(fechaNacimiento);
        if (!coincide) {
            return new Resultado(false, null, "Los datos no coinciden con los registrados en RENIEC para el DNI " + dni);
        }
        return new Resultado(true, nombreCompleto, "Identidad validada correctamente");
    }

    /** Compara sin tildes, sin mayúsculas y sin espacios repetidos. */
    private static String normalizar(String texto) {
        String sinTildes = Normalizer.normalize(texto.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sinTildes.replaceAll("\\s+", " ").toUpperCase();
    }
}
