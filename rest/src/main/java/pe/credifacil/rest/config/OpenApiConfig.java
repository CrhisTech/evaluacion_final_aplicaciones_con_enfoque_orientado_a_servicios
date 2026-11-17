package pe.credifacil.rest.config;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import pe.credifacil.rest.dto.ErrorResponse;

import java.util.Map;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI credifacilOpenApi() {
        return new OpenAPI().info(new Info()
                .title("CrediFácil – API REST")
                .version("1.0.0")
                .description("Solicitudes de préstamo personal, evaluación del analista, contrato y notificaciones"));
    }

    /** Documenta en todas las operaciones las respuestas de error 400, 404, 409 y 500 con el formato ErrorResponse. */
    @Bean
    public OpenApiCustomizer respuestasDeError() {
        return openApi -> {
            ModelConverters.getInstance().read(ErrorResponse.class)
                    .forEach((nombre, schema) -> openApi.getComponents().addSchemas(nombre, schema));
            Map<String, String> errores = Map.of(
                    "400", "Datos inválidos",
                    "404", "Recurso no encontrado",
                    "409", "Conflicto con el estado actual",
                    "500", "Error interno");
            openApi.getPaths().values().forEach(path -> path.readOperations().forEach(op ->
                    errores.forEach((codigo, descripcion) -> op.getResponses().putIfAbsent(codigo, new ApiResponse()
                            .description(descripcion)
                            .content(new Content().addMediaType("application/json", new MediaType()
                                    .schema(new Schema<>().$ref("#/components/schemas/ErrorResponse"))))))));
        };
    }
}
