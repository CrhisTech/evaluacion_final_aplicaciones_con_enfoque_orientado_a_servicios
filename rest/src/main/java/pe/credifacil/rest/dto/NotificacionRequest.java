package pe.credifacil.rest.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record NotificacionRequest(
        @NotBlank(message = "es obligatorio") String destinatario,
        @NotNull(message = "es obligatorio (EMAIL o SMS)") Canal canal,
        @NotNull(message = "es obligatoria") Plantilla plantilla,
        Map<String, Object> datos) {

    public enum Canal { EMAIL, SMS }

    public enum Plantilla { SOLICITUD_RECHAZADA, CODIGO_OTP, DESEMBOLSO_REALIZADO }
}
