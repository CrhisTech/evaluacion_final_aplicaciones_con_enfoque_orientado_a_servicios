# evaluacion_final_aplicaciones_con_enfoque_orientado_a_servicios

**CrediFácil – Solicitud y aprobación de préstamo personal en línea**

Proyecto integrador del curso *Aplicaciones con Enfoque Orientado a Servicios* (IDAT). Modela y automatiza, con servicios web SOAP y REST orquestados por un proceso BPEL, el trámite de solicitud de un préstamo personal en una financiera ficticia.

## De qué trata

CrediFácil otorga préstamos personales de S/ 500 a S/ 20 000, a plazos de 6 a 36 meses. Hoy el trámite es presencial y demora de 3 a 5 días. El sistema lo lleva a la web:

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

El sistema se organiza en capas. El portal solo habla con la API REST. La API inicia el proceso BPEL, que orquesta los servicios SOAP en el orden definido en el diagrama BPMN.

```mermaid
flowchart LR
    U([Solicitante / Analista / Tesorería]) --> P[Portal web]
    P -->|HTTP + JSON| R[API REST]
    R --> DB[(Base de datos)]
    R -->|SOAP: iniciarSolicitud| B[Proceso BPEL<br/>ProcesoPrestamoService]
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
| Proceso BPEL | Orquesta los servicios SOAP según el BPMN y decide la ruta (rechazo, aprobación automática o revisión) |
| Servicios SOAP | Validación de identidad, central de riesgos, score crediticio y desembolso |
| Base de datos | Guarda solicitudes, evaluaciones, contratos y desembolsos |

### Servicios SOAP

| Servicio | Operación | Entrada | Salida |
| --- | --- | --- | --- |
| ProcesoPrestamoService (BPEL) | iniciarSolicitud | idSolicitud, dni, nombres, apellidos, fechaNacimiento, ingresoMensual, monto, plazoMeses, cuentaCCI | idSolicitud, estado |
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

El detalle de entradas y salidas está en el Entregable 1 (`docs/`).

## Estructura del repositorio

```
evafinal/
├── bpel/      # Proceso BPEL de orquestación (ProcesoPrestamoService)
├── bpmn/      # Diagrama BPMN del proceso (.bpmn, PNG y PDF)
├── docs/      # Informes de los entregables
├── rest/      # API REST y colección de Postman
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
