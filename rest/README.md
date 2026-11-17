# CrediFácil – API REST

API que consumiría el portal web: solicitudes, bandeja del analista, contrato y notificaciones. El portal está fuera del alcance de esta entrega, así que por ahora los endpoints se prueban con Postman. Está hecha con **Java 21 + Spring Boot 3.5 (Spring Web + Bean Validation)**. Los datos se guardan en memoria, así que se borran al reiniciar.

## Endpoints

Base: `http://localhost:8082`

| Método | Ruta | Respuesta correcta | Tarea BPMN |
| --- | --- | --- | --- |
| POST | `/api/solicitudes` | 201 + cabecera `Location` | Registrar solicitud |
| GET | `/api/solicitudes/{id}` | 200 | Consulta de estado |
| GET | `/api/evaluaciones/pendientes?page=0&size=10` | 200 + cabecera `X-Total-Count` | Evaluar solicitud (bandeja) |
| PUT | `/api/solicitudes/{id}/evaluacion` | 200 | Evaluar solicitud |
| GET | `/api/solicitudes/{id}/contrato` | 200 | Generar cronograma y contrato |
| POST | `/api/solicitudes/{id}/aceptacion` | 200 | Aceptar contrato |
| POST | `/api/notificaciones` | 202 | Notificar rechazo / desembolso |

El contrato OpenAPI está en http://localhost:8082/v3/api-docs y la documentación interactiva en http://localhost:8082/swagger-ui.html.

## Cómo ejecutarla

Requisito: JDK 21. No hace falta instalar Maven; el proyecto trae Maven Wrapper.

```bash
cd rest
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

O como JAR:

```bash
./mvnw package
java -jar target/credifacil-rest-1.0.0.jar
```

## Cómo probarla

Con la API levantada, en Postman envía cada petición a `http://localhost:8082` con el header `Content-Type: application/json` cuando lleve cuerpo. Los datos se guardan en memoria; reinicia la API para volver a los datos de ejemplo.

## Datos de ejemplo al arrancar

El paso que calcula el score y decide la ruta lo hará el proceso BPEL. Mientras tanto, la API arranca con 3 solicitudes ya evaluadas para poder probar la bandeja del analista y el contrato:

| id | Solicitante | Monto | Plazo | Score | Estado |
| --- | --- | --- | --- | --- | --- |
| 1001 | María Elena López Torres | S/ 6 000 | 24 meses | 620 (MEDIO) | EN_REVISION |
| 1002 | Juan Carlos Pérez García | S/ 8 000 | 24 meses | 780 (BAJO) | EN_REVISION |
| 1003 | Ana Lucía Quispe Mamani | S/ 3 000 | 12 meses | 950 (BAJO) | APROBADA |

Las solicitudes nuevas empiezan en el id 1004 con estado `REGISTRADA`.

## Reglas de negocio

- **Registro:** DNI de 8 dígitos, celular de 9 dígitos que empiece con 9, CCI de 20 dígitos, monto de S/ 500 a S/ 20 000, plazo de 6 a 36 meses y solicitante mayor de edad. Un DNI no puede tener dos solicitudes en curso.
- **Evaluación del analista:** solo se puede evaluar una solicitud en estado `EN_REVISION`. La decisión es `APROBADA` o `RECHAZADA`.
- **Contrato:** solo existe para solicitudes aprobadas. El cronograma usa el método francés con TEA de 29.90 % (riesgo BAJO) o 39.90 % (riesgo MEDIO). Son valores de ejemplo.
- **Aceptación:** pide `aceptaTerminos: true` y el código OTP. El OTP es simulado (`123456`, se cambia en `application.properties`). Tras 3 intentos fallidos el contrato se bloquea.
- **Notificaciones:** el envío es simulado; el mensaje queda en el log. Para `EMAIL` el destinatario debe ser un correo y para `SMS`, un celular.

Estados de una solicitud: `REGISTRADA → EN_EVALUACION → EN_REVISION → APROBADA / RECHAZADA → CONTRATO_FIRMADO → DESEMBOLSADA`.

## Errores

Todos los errores tienen el mismo formato:

```json
{ "codigo": "SOLICITUD_NO_ENCONTRADA", "mensaje": "No existe la solicitud 9999", "timestamp": "2026-11-16T17:50:17-05:00" }
```

| HTTP | Códigos |
| --- | --- |
| 400 | `DATOS_INVALIDOS`, `JSON_INVALIDO`, `PARAMETRO_INVALIDO`, `OTP_INVALIDO`, `TERMINOS_NO_ACEPTADOS`, `DESTINATARIO_INVALIDO` |
| 404 | `SOLICITUD_NO_ENCONTRADA`, `RECURSO_NO_ENCONTRADO` |
| 405 | `METODO_NO_PERMITIDO` |
| 409 | `SOLICITUD_DUPLICADA`, `ESTADO_INVALIDO`, `CONTRATO_YA_FIRMADO`, `OTP_BLOQUEADO` |
| 500 | `ERROR_INTERNO` |

## Estructura

```
rest/
├── pom.xml
└── src/main/java/pe/credifacil/rest/
    ├── controller/   # SolicitudController, EvaluacionController, NotificacionController
    ├── dto/          # peticiones y respuestas (records con validaciones)
    ├── model/        # Solicitud, Contrato, Cuota, EstadoSolicitud
    ├── service/      # lógica y almacenamiento en memoria
    ├── exception/    # ApiException y manejador global de errores
    └── config/       # datos del contrato OpenAPI
```
