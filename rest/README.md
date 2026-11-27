# CrediFácil – API REST

API que consumiría el portal web: solicitudes, bandeja del analista, contrato y notificaciones. El portal está fuera del alcance de esta entrega, así que por ahora los endpoints se prueban con Postman. Está hecha con **Java 21 + Spring Boot 3.5 (Spring Web + Bean Validation + Spring Data JPA)** y guarda los datos en una base **H2** en archivo (`rest/data/`), así que se conservan al reiniciar.

Al registrar una solicitud, la API inicia el **proceso BPEL** (`bpel/`, puerto 8083), que hace la evaluación automática y va actualizando el estado. Cuando el analista decide o el cliente firma, la API se lo avisa al proceso. Si el motor BPEL no está levantado, la API sigue funcionando y solo deja un aviso en el log.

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
| PUT | `/api/solicitudes/{id}/estado` | 200 | Uso interno: lo llama el proceso BPEL al avanzar la solicitud |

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

Con la API levantada, en Postman envía cada petición a `http://localhost:8082` con el header `Content-Type: application/json` cuando lleve cuerpo. Los datos quedan en la base H2; para volver a los datos de ejemplo, detén la API y borra la carpeta `rest/data/`.

El guion de la demo con el proceso BPEL está en [`bpel/README.md`](../bpel/README.md).

## Base de datos (H2)

Archivo `rest/data/db_credifacil.mv.db`. Las tablas las crea `schema.sql` y los datos de ejemplo `data.sql`:

| Tabla | Contenido |
| --- | --- |
| `cre_solicitud` | Solicitudes y su estado en el proceso |
| `cre_contrato` | Contrato de cada solicitud aprobada |
| `cre_contrato_cuota` | Cronograma de cuotas del contrato |
| `cre_notificacion` | Correos y SMS enviados (simulados) |

Consola web: http://localhost:8082/h2-console, con JDBC URL `jdbc:h2:file:./data/db_credifacil`, usuario `sa` y sin clave.

## Datos de ejemplo

La evaluación automática la hace el proceso BPEL. Además, `data.sql` carga 3 solicitudes ya evaluadas para probar la bandeja del analista y el contrato sin pasar por el proceso (no tienen una instancia BPEL, así que al evaluarlas el proceso solo deja un aviso en el log):

| id | Solicitante | Monto | Plazo | Score | Estado |
| --- | --- | --- | --- | --- | --- |
| 1001 | María Elena López Torres | S/ 6 000 | 24 meses | 620 (MEDIO) | EN_REVISION |
| 1002 | Juan Carlos Pérez García | S/ 8 000 | 24 meses | 780 (BAJO) | EN_REVISION |
| 1003 | Ana Lucía Quispe Mamani | S/ 3 000 | 12 meses | 950 (BAJO) | APROBADA |

Las solicitudes nuevas empiezan en el id 1004. La respuesta del registro trae el estado que devolvió el proceso BPEL (`EN_EVALUACION`), o `REGISTRADA` si el motor no está levantado.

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
    ├── model/        # entidades JPA: Solicitud, Contrato, CuotaContrato, Notificacion
    ├── service/      # lógica de negocio
    ├── repository/   # repositorios Spring Data JPA (H2)
    ├── bpel/         # ProcesoBpelClient: cliente SOAP del proceso BPEL
    ├── exception/    # ApiException y manejador global de errores
    └── config/       # datos del contrato OpenAPI
```
