package pe.credifacil.soap.service;

import org.springframework.stereotype.Service;
import pe.credifacil.soap.exception.DatosInvalidosException;

import java.math.BigDecimal;
import java.util.Map;

/** Simula la central de riesgos. Un documento sin registros se devuelve como NORMAL y sin deudas. */
@Service
public class CentralRiesgoService {

    public record Historial(String calificacionSBS, BigDecimal deudaTotal, int numeroEntidades, int diasMoraMaximo) { }

    private static final Map<String, Historial> REGISTROS = Map.of(
            "45678912", new Historial("NORMAL", new BigDecimal("2500.00"), 1, 0),
            "71234567", new Historial("CPP", new BigDecimal("8000.00"), 2, 15),
            "40123456", new Historial("DEFICIENTE", new BigDecimal("15000.00"), 3, 75),
            "47896541", new Historial("NORMAL", new BigDecimal("0.00"), 0, 0),
            "43219876", new Historial("PERDIDA", new BigDecimal("32000.00"), 4, 400));

    private static final Historial SIN_REGISTROS = new Historial("NORMAL", new BigDecimal("0.00"), 0, 0);

    public Historial consultar(String tipoDocumento, String numeroDocumento) {
        if ("DNI".equals(tipoDocumento) && !numeroDocumento.matches("\\d{8}")) {
            throw new DatosInvalidosException("El DNI debe tener 8 dígitos");
        }
        if ("CE".equals(tipoDocumento) && !numeroDocumento.matches("[A-Za-z0-9]{9,12}")) {
            throw new DatosInvalidosException("El carné de extranjería debe tener de 9 a 12 caracteres alfanuméricos");
        }
        return REGISTROS.getOrDefault(numeroDocumento, SIN_REGISTROS);
    }
}
