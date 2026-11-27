
**CrediFácil – Solicitud y aprobación de préstamo personal en línea**

Proyecto del curso *Aplicaciones con Enfoque Orientado a Servicios* (IDAT). Modela y automatiza, con servicios web SOAP y REST orquestados por un proceso BPEL, el trámite de solicitud de un préstamo personal en una financiera ficticia.

## De qué trata

CrediFácil otorga préstamos personales. Hoy el trámite es presencial y demora de 3 a 5 días. El sistema lo lleva a la web:

1. El solicitante registra su solicitud en el portal (datos personales, ingresos, monto, plazo y cuenta CCI).
2. El sistema valida su identidad con el DNI.
3. El sistema consulta su historial en la central de riesgos.
4. El sistema calcula el score y decide: rechazo, aprobación automática o revisión por un analista.
5. Si hace falta, el analista de créditos aprueba o rechaza la solicitud.
6. El sistema genera el cronograma de pagos y el contrato.
7. El solicitante acepta el contrato con un código OTP.
8. Tesorería desembolsa el préstamo y, en paralelo, el sistema envía el contrato y el cronograma.

**Dentro del alcance:** préstamos personales en soles, una cuenta destino por solicitud y servicios externos simulados (RENIEC, central de riesgos y banco).
**Fuera del alcance:** cobranza de cuotas, refinanciamiento, préstamos con garantía y conexión real con entidades externas.

## Arquitectura

El sistema se organiza en capas. El portal solo habla con la API REST. La API inicia el proceso BPEL, que orquesta los servicios SOAP y la API REST en el orden definido en el diagrama BPMN.

```mermaid
flowchart LR
    U([Solicitante / Analista / Tesorería]) --> P[Portal web]
    P -->|HTTP + JSON| R[API REST]
    R --> DB[(Base de datos H2)]
    R -->|SOAP: iniciarSolicitud| B[Proceso BPEL<br/>ProcesoPrestamoService]
    B -->|REST: estado| R
    B -->|SOAP| S1[ValidacionIdentidadService]
    B -->|SOAP| S2[CentralRiesgoService<br/>simulado]
    B -->|SOAP| S3[EvaluacionCrediticiaService]
    B -->|SOAP| S4[DesembolsoService]
    B -->|REST| N[Notificaciones]
```

| Capa | Responsabilidad |
| --- | --- |
| Portal web | Formulario de solicitud, consulta de estado, bandeja del analista y aceptación del contrato |
| API REST | Solicitudes, evaluación del analista, contrato y notificaciones; punto de entrada del portal |
| Proceso BPEL | Orquesta los servicios SOAP y REST según el BPMN y decide la ruta (rechazo, aprobación automática o revisión) |
| Servicios SOAP | Validación de identidad, central de riesgos, score crediticio y desembolso |
| Base de datos | H2 en archivo, usada por la API REST: solicitudes, contratos, cuotas y notificaciones |

### Servicios SOAP

| Servicio | Operación | Entrada | Salida |
| --- | --- | --- | --- |
| ProcesoPrestamoService (BPEL) | iniciarSolicitud | idSolicitud, dni, nombres, apellidos, fechaNacimiento, email, telefono, ingresoMensual, monto, plazoMeses, cuentaCCI | idSolicitud, estado, mensaje |
| ProcesoPrestamoService (BPEL) | registrarDecisionAnalista (one-way) | idSolicitud, decision, comentario, idAnalista | — |
| ProcesoPrestamoService (BPEL) | aceptarContrato (one-way) | idSolicitud, idContrato | — |
| ValidacionIdentidadService | validarIdentidad | dni, nombres, apellidos, fechaNacimiento | identidadValida, nombreCompleto, mensaje |
| CentralRiesgoService | consultarHistorial | tipoDocumento, numeroDocumento | calificacionSBS, deudaTotal, numeroEntidades, diasMoraMaximo |
| EvaluacionCrediticiaService | calcularScore | ingresoMensual, deudaTotal, calificacionSBS, monto, plazoMeses | score, nivelRiesgo, decision |
| DesembolsoService | registrarDesembolso | idPrestamo, cuentaCCI, monto, moneda | idOperacion, estado, fechaHora |

### API REST

| Método | Ruta | Descripción |
| --- | --- | --- |
| POST | `/api/solicitudes` | Registra una solicitud |
| GET | `/api/solicitudes/{id}` | Consulta el estado de una solicitud |
| GET | `/api/evaluaciones/pendientes` | Bandeja de solicitudes para el analista |
| PUT | `/api/solicitudes/{id}/evaluacion` | Registra la decisión del analista |
| GET | `/api/solicitudes/{id}/contrato` | Devuelve el contrato y el cronograma |
| POST | `/api/solicitudes/{id}/aceptacion` | Acepta el contrato con código OTP |
| POST | `/api/notificaciones` | Envía una notificación por correo o SMS |
| PUT | `/api/solicitudes/{id}/estado` | Actualiza el estado (lo llama el proceso BPEL) |

El detalle de entradas y salidas está en el Entregable 1 (`docs/`).

## Cómo ejecutar y probar los servicios

Son tres proyectos Spring Boot independientes: `soap/` (8081), `rest/` (8082) y `bpel/` (8083, el motor que ejecuta el proceso BPEL). Los servicios SOAP se prueban con **SoapUI**, la API REST con **Postman** y la orquestación se revisa también en Postman, con la traza en JSON que expone el motor BPEL. Solo la API REST usa base de datos (**H2**, en la carpeta `rest/data/`). El motor BPEL guarda su traza en memoria y los servicios SOAP simulan entidades externas y también trabajan en memoria.

### Requisitos

- JDK 21.
- SoapUI, para los servicios SOAP.
- Postman, para la API REST.
- No hace falta instalar Maven: cada proyecto trae Maven Wrapper (`mvnw` / `mvnw.cmd`).

### 1. Levantar los servicios

Abre una terminal por servicio:

```bash
# Servicios SOAP → http://localhost:8081
cd soap
mvnw.cmd spring-boot:run        # Linux/macOS: ./mvnw spring-boot:run

# API REST → http://localhost:8082
cd rest
mvnw.cmd spring-boot:run

# Proceso BPEL → http://localhost:8083
cd bpel
mvnw.cmd spring-boot:run
```

También se pueden ejecutar desde el IDE con la clase `CredifacilSoapApplication`, `CredifacilRestApplication` o `CredifacilBpelApplication`. Si el IDE no carga las dependencias, actualiza el proyecto Maven antes de ejecutar.

Para comprobar que están arriba:

| Servicio | Abrir en el navegador |
| --- | --- |
| SOAP | http://localhost:8081/ws/identidad.wsdl |
| REST | http://localhost:8082/swagger-ui.html |
| BPEL | http://localhost:8083/ws/proceso.wsdl y http://localhost:8083/api/instancias |
| BD de la API | http://localhost:8082/h2-console (JDBC URL `jdbc:h2:file:./data/db_credifacil`, usuario `sa`, sin clave) |

### 2. Probar los servicios SOAP con SoapUI

1. En SoapUI: **File → New SOAP Project**.
2. En **Initial WSDL** pega `http://localhost:8081/ws/identidad.wsdl`, deja marcada la opción **Create Requests** y pulsa **OK**.
3. Agrega los otros tres servicios: clic derecho en el proyecto → **Add WSDL** y pega cada URL de la tabla.
4. Despliega una operación y abre su petición **Request 1**. SoapUI ya trae el sobre SOAP armado, con `?` en cada campo y el endpoint `http://localhost:8081/ws`.
5. Reemplaza los `?` por los datos de prueba y pulsa ▶ (Submit). La respuesta aparece en el panel de la derecha.

| Servicio | Operación | WSDL |
| --- | --- | --- |
| ValidacionIdentidadService | validarIdentidad | http://localhost:8081/ws/identidad.wsdl |
| CentralRiesgoService | consultarHistorial | http://localhost:8081/ws/centralRiesgo.wsdl |
| EvaluacionCrediticiaService | calcularScore | http://localhost:8081/ws/evaluacion.wsdl |
| DesembolsoService | registrarDesembolso | http://localhost:8081/ws/desembolso.wsdl |

Ejemplo, validar identidad (`validarIdentidad` → **Request 1**):

```xml
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:iden="http://credifacil.pe/soap/identidad">
   <soapenv:Header/>
   <soapenv:Body>
      <iden:validarIdentidadRequest>
         <iden:dni>45678912</iden:dni>
         <iden:nombres>Juan Carlos</iden:nombres>
         <iden:apellidos>Perez Garcia</iden:apellidos>
         <iden:fechaNacimiento>1990-05-14</iden:fechaNacimiento>
      </iden:validarIdentidadRequest>
   </soapenv:Body>
</soapenv:Envelope>
```

Respuesta esperada: `identidadValida` = `true`.

Datos para probar las otras operaciones:

| Operación | Datos de prueba | Respuesta esperada |
| --- | --- | --- |
| consultarHistorial | `tipoDocumento` = `DNI`, `numeroDocumento` = `71234567` | `calificacionSBS` = `CPP`, `deudaTotal` = `8000.00` |
| calcularScore | `ingresoMensual` = `3500`, `deudaTotal` = `2500.00`, `calificacionSBS` = `NORMAL`, `monto` = `4000`, `plazoMeses` = `12` | `score` = `1000`, `decision` = `APROBAR` |
| registrarDesembolso | `idPrestamo` = `PRE-1003`, `cuentaCCI` = `00305500987654321098`, `monto` = `3000.00`, `moneda` = `PEN` | `estado` = `PROCESADO` |

Si los datos no cumplen el XSD o una regla de negocio, el servicio responde un **SOAP Fault**. Los DNI de prueba y las reglas del score están en [`soap/README.md`](soap/README.md).

### 3. Probar la API REST

En Postman, envía cada petición a `http://localhost:8082`. Las que llevan cuerpo usan el header `Content-Type: application/json` y body **raw → JSON**.

La base de datos trae 3 solicitudes de ejemplo para probar los endpoints sin pasar por el proceso BPEL:

| id | Estado inicial | Sirve para probar |
| --- | --- | --- |
| 1001 | EN_REVISION | Bandeja del analista y evaluación |
| 1002 | EN_REVISION | Bandeja del analista y evaluación |
| 1003 | APROBADA | Contrato y aceptación con OTP |

Orden sugerido de pruebas:

| # | Petición | Cuerpo | Respuesta esperada |
| --- | --- | --- | --- |
| 1 | `POST /api/solicitudes` | `{"dni":"40123456","nombres":"Carlos Alberto","apellidos":"Ramírez Soto","fechaNacimiento":"1985-03-20","email":"carlos.ramirez@correo.pe","telefono":"956123478","ingresoMensual":5200,"monto":7000,"plazoMeses":18,"cuentaCCI":"00219311122233344455"}` | 201, `estado` = `EN_EVALUACION` (lo responde el proceso BPEL; `REGISTRADA` si el motor no está levantado), id 1004 en una BD nueva |
| 2 | `GET /api/solicitudes/1004` | — | 200 con el estado de la solicitud |
| 3 | `GET /api/evaluaciones/pendientes?page=0&size=10` | — | 200 con las solicitudes 1001 y 1002 |
| 4 | `PUT /api/solicitudes/1001/evaluacion` | `{"decision":"APROBADA","comentario":"Ingresos sustentados","idAnalista":"AN-01"}` | 200, `estado` = `APROBADA` |
| 5 | `GET /api/solicitudes/1003/contrato` | — | 200 con la TEA, la cuota y el cronograma de 12 cuotas |
| 6 | `POST /api/solicitudes/1003/aceptacion` | `{"aceptaTerminos":true,"codigoOTP":"123456"}` | 200, `estado` = `FIRMADO` |
| 7 | `POST /api/notificaciones` | `{"destinatario":"ana.quispe@correo.pe","canal":"EMAIL","plantilla":"DESEMBOLSO_REALIZADO","datos":{"idSolicitud":1003}}` | 202, `estado` = `ENVIADA` |

Como los datos se conservan, si el DNI 40123456 ya tiene una solicitud en curso el paso 1 responde 409 (`SOLICITUD_DUPLICADA`); para volver al estado inicial borra `rest/data/` con la API detenida. El código OTP es simulado (`123456`). Los errores devuelven siempre `codigo`, `mensaje` y `timestamp` con HTTP 400, 404, 409 o 500. El detalle de cada endpoint y sus reglas está en [`rest/README.md`](rest/README.md).

### 4. Ver la orquestación BPEL

Con los tres servicios levantados, registra una solicitud desde Postman y consulta `GET http://localhost:8083/api/instancias/{idInstancia}/actividades`: devuelve, actividad por actividad, cómo el proceso llamó a los servicios SOAP y REST. El guion con los cuatro escenarios (aprobación automática, revisión por analista, rechazo e identidad inválida) está en [`bpel/README.md`](bpel/README.md).

## Estructura del repositorio

```
evafinal/
├── bpel/      # Motor y proceso BPEL de orquestación (ProcesoPrestamo.bpel, WSDL y deploy.xml)
├── bpmn/      # Diagrama BPMN del proceso (.bpmn, PNG y PDF)
├── docs/      # Informes de los entregables
├── rest/      # API REST
├── soap/      # Servicios SOAP: WSDL, XSD e implementación
└── README.md
```

## Equipo

| Integrante | Rol |
| --- | --- |
| Crhistopher Capcha Gamarra | Coordinador y analista de negocio |
| Jim Zuñiga Fernandez | Modelador BPMN |
| Wilfredo Janampa Berrospi | Desarrollador de servicios SOAP |
| Jose Adhler Vasquez Cayo | Desarrollador de servicios REST |
| Yasuri Maria Soleil Vasquez Huacause | Integrador BPEL y pruebas |
