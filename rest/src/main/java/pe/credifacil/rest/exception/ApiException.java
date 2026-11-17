package pe.credifacil.rest.exception;

import org.springframework.http.HttpStatus;

/** Error de negocio con su código HTTP y un código legible para el cliente. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String codigo;

    public ApiException(HttpStatus status, String codigo, String mensaje) {
        super(mensaje);
        this.status = status;
        this.codigo = codigo;
    }

    public static ApiException noEncontrada(Long id) {
        return new ApiException(HttpStatus.NOT_FOUND, "SOLICITUD_NO_ENCONTRADA", "No existe la solicitud " + id);
    }

    public static ApiException conflicto(String codigo, String mensaje) {
        return new ApiException(HttpStatus.CONFLICT, codigo, mensaje);
    }

    public static ApiException datosInvalidos(String codigo, String mensaje) {
        return new ApiException(HttpStatus.BAD_REQUEST, codigo, mensaje);
    }

    public HttpStatus getStatus() { return status; }
    public String getCodigo() { return codigo; }
}
