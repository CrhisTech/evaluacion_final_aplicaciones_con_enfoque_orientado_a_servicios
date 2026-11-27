# CrediFácil – Proceso BPEL (orquestación)

Motor BPEL que ejecuta el proceso `ProcesoPrestamo.bpel` (WS-BPEL 2.0). El proceso se publica como servicio web SOAP y **orquesta** los servicios del proyecto: los cuatro servicios SOAP (puerto 8081) y la API REST (puerto 8082). Está hecho con **Java 21 + Spring Boot 3.5**, no usa base de datos: guarda en memoria la traza de cada instancia y la expone en JSON para revisarla desde Postman.

| Qué | Dónde |
| --- | --- |
| Instancias del proceso (JSON) | `GET http://localhost:8083/api/instancias` |
| Traza de una instancia (JSON) | `GET http://localhost:8083/api/instancias/{idInstancia}/actividades` |
| Estructura del proceso (JSON) | `GET http://localhost:8083/api/proceso` |
| Servicio SOAP del proceso | `POST http://localhost:8083/ws/proceso` |
| WSDL del proceso | http://localhost:8083/ws/proceso.wsdl |

## Cómo se armó (pasos de la guía del tema 6)

| Paso de la guía | Archivo |
| --- | --- |
| 1. Conocer los servicios web implicados | `src/main/resources/proceso/wsdl/identidad.wsdl`, `centralRiesgo.wsdl`, `evaluacion.wsdl`, `desembolso.wsdl` (copiados del proyecto `soap/`) y `ApiRest.wsdl` (las dos operaciones REST que usa el proceso) |
| 2. Definir el WSDL del proceso BPEL | `proceso/wsdl/ProcesoPrestamo.wsdl`: portType `ProcesoPrestamoPort` con 3 operaciones (`iniciarSolicitud`, `registrarDecisionAnalista`, `aceptarContrato`) |
| 3. Definir los partner link types | En `ProcesoPrestamo.wsdl`: `IdentidadLT`, `CentralRiesgoLT`, `EvaluacionLT`, `DesembolsoLT`, `ApiRestLT` y `ClienteProcesoLT` |
| 4. Desarrollar el proceso BPEL | `proceso/ProcesoPrestamo.bpel`: `<import>`, `<partnerLinks>`, `<variables>`, `<correlationSets>` y el cuerpo `<sequence>` |
| Despliegue | `proceso/deploy.xml`: dónde está cada partner y si se le habla por SOAP o por REST |

## Del BPMN al BPEL

| Elemento del BPMN | Actividad BPEL | Nombre en el `.bpel` |
| --- | --- | --- |
| Evento de inicio (solicitud registrada) | `<receive createInstance="yes">` + `<reply>` | `RecibirSolicitud`, `ResponderEnEvaluacion` |
| Validar identidad (DNI) | `<invoke>` SOAP | `ValidarIdentidad` → `reniec.validarIdentidad` |
| Compuerta: ¿identidad válida? | `<if>` | `IdentidadValida` |
| Solicitar historial a la central de riesgos | `<invoke>` SOAP | `ConsultarHistorial` → `centralRiesgo.consultarHistorial` |
| Calcular score crediticio | `<assign>` (pasa la deuda y la calificación) + `<invoke>` SOAP | `PrepararCalculoScore`, `CalcularScore` |
| Asignar decisión REVISAR (si la central no responde) | `<scope>` + `<faultHandlers><catchAll>` | `EvaluarRiesgo`, `AsignarDecisionRevisar` |
| Compuerta: rechazar / revisar / aprobar | `<if>` / `<elseif>` / `<else>` | `DecisionScore` |
| Evaluar solicitud (analista) | `<receive>` correlacionado | `EsperarDecisionAnalista` |
| Aceptar contrato (OTP) | `<receive>` correlacionado | `EsperarAceptacionContrato` |
| Desembolsar préstamo | `<invoke>` SOAP | `RegistrarDesembolso` → `banco.registrarDesembolso` |
| Actualizar el estado de la solicitud | `<invoke>` REST | `Marcar…` → `PUT /api/solicitudes/{id}/estado` |
| Compuerta paralela: desembolso + envío del contrato | `<flow>` con 3 `<invoke>` REST | `CerrarEnParalelo` |
| Notificar (correo / SMS) | `<invoke>` REST | `Notificar…`, `EnviarContratoPorCorreo`, `EnviarAvisoPorSMS` → `POST /api/notificaciones` |
| Eventos de fin (rechazo) | `<exit>` | `FinRechazoIdentidad`, `FinRechazo`, `FinRechazoAnalista` |

**Correlación:** el `correlationSet` `csSolicitud` usa la propiedad `idSolicitud` (con sus `propertyAlias` en el WSDL). Por eso, cuando el analista decide o el cliente firma, el motor despierta a la instancia correcta aunque haya varias corriendo.

**Respuesta inmediata:** el `<reply>` va al inicio y devuelve `EN_EVALUACION`, porque el proceso puede durar días esperando al analista o la firma del cliente.

## Quién llama a quién

```
Postman ──REST──▶ API REST (8082) ──SOAP iniciarSolicitud──▶ Proceso BPEL (8083)
                     ▲  │  BD H2                                │
                     │  └── registrarDecisionAnalista ─────────▶│  (analista: PUT .../evaluacion)
                     │  └── aceptarContrato ───────────────────▶│  (cliente:  POST .../aceptacion)
                     │                                          │
                     └─────── REST: estado y notificaciones ◀───┤
                                                                ├──SOAP──▶ Servicios SOAP (8081)
                                                                │          RENIEC · Central de riesgos
                                                                │          Evaluación · Banco
```

## Cómo ejecutarlo

Requisito: JDK 21. No hace falta Maven, el proyecto trae Maven Wrapper. Levanta **los tres** servicios, cada uno en su terminal (el orden no importa):

```bash
cd soap && mvnw.cmd spring-boot:run     # 8081
cd rest && mvnw.cmd spring-boot:run     # 8082
cd bpel && mvnw.cmd spring-boot:run     # 8083
```

En Linux/macOS usa `./mvnw`. Desde el IDE, ejecuta `CredifacilBpelApplication`.

Al arrancar, el log muestra `Proceso ProcesoPrestamo desplegado. Operaciones: [...]`.

## Guion de la demo en clase

Todo se hace desde Postman. Las peticiones del negocio van a la **API REST** (`http://localhost:8082`) y, para mostrar cómo orquesta el BPEL, se consulta la traza del **motor** (`http://localhost:8083`):

- `GET http://localhost:8083/api/instancias` → la instancia más reciente aparece primero, con su `estado` (`EN_EJECUCION`, `ESPERANDO`, `COMPLETADA`, `TERMINADA`, `FALLIDA`), el `idSolicitud` que la correlaciona y la `actividadActual`.
- `GET http://localhost:8083/api/instancias/{idInstancia}/actividades` → una entrada por actividad BPEL, en orden. `tipo` es la actividad (`receive`, `invoke`, `assign`, `if`, `flow`, `reply`, `exit`); `partnerLink`, `operacion` y `binding` (`SOAP` o `REST`) dicen a qué servicio llamó; `detalle` dice a qué URL o qué rama tomó; `entrada` y `salida` traen el XML o el JSON que viajó.

La consola del motor también muestra cada paso (`[instancia 1] <invoke> ValidarIdentidad → reniec.validarIdentidad`).

El motor espera 0,7 s entre actividades, así que una evaluación completa tarda unos 10 s: alcanza para consultar en Postman los estados intermedios (`EN_EVALUACION` → `APROBADA`). Se cambia con `credifacil.bpel.pausa-ms` en `application.properties` (`0` = sin pausa).

### Escenario 1 · Aprobación automática y desembolso

1. `POST /api/solicitudes`

   ```json
   {"dni":"41526374","nombres":"Rosa María","apellidos":"Flores Díaz","fechaNacimiento":"1993-04-12","email":"rosa.flores@correo.pe","telefono":"987111222","ingresoMensual":3000,"monto":3000,"plazoMeses":12,"cuentaCCI":"00219312345678901234"}
   ```

   Responde **201** con `estado` = `EN_EVALUACION` (lo devolvió el `<reply>` del proceso). En la traza (`GET /api/instancias/{id}/actividades` en el 8083) se ve: `MarcarEnEvaluacion` (REST) → `ValidarIdentidad` (SOAP) → `ConsultarHistorial` (SOAP) → `CalcularScore` (SOAP) → `DecisionScore` va por `else` → `MarcarAprobada` (REST) → se queda **ESPERANDO** en `EsperarAceptacionContrato`.
2. `GET /api/solicitudes/{id}` → `APROBADA`, score 1000.
3. `GET /api/solicitudes/{id}/contrato` → cronograma.
4. `POST /api/solicitudes/{id}/aceptacion` con `{"aceptaTerminos":true,"codigoOTP":"123456"}` → la instancia despierta por **correlación**, llama a `RegistrarDesembolso` (SOAP) y en el `<flow>` ejecuta **en paralelo** `MarcarDesembolsada`, `EnviarContratoPorCorreo` y `EnviarAvisoPorSMS` (REST). Estado final: `DESEMBOLSADA`, instancia `COMPLETADA`.

### Escenario 2 · Revisión por el analista

1. `POST /api/solicitudes`

   ```json
   {"dni":"40123456","nombres":"Carlos Alberto","apellidos":"Ramírez Soto","fechaNacimiento":"1985-03-20","email":"carlos.ramirez@correo.pe","telefono":"956123478","ingresoMensual":5200,"monto":7000,"plazoMeses":18,"cuentaCCI":"00219311122233344455"}
   ```

   Calificación DEFICIENTE → score 550, riesgo MEDIO → `DecisionScore` va por `elseif` REVISAR → `MarcarEnRevision` → la instancia queda **ESPERANDO** en `EsperarDecisionAnalista`.
2. `GET /api/evaluaciones/pendientes` → aparece la solicitud.
3. `PUT /api/solicitudes/{id}/evaluacion` con `{"decision":"APROBADA","comentario":"Ingresos sustentados","idAnalista":"AN-01"}` → la instancia despierta y pasa a esperar la firma. Con `"RECHAZADA"` envía el correo de rechazo y termina con `<exit>`.
4. Sigue con la aceptación como en el escenario 1.

### Escenario 3 · Rechazo automático

`POST /api/solicitudes` con el DNI `43219876` (calificación PÉRDIDA):

```json
{"dni":"43219876","nombres":"Pedro José","apellidos":"Huamán Rojas","fechaNacimiento":"1978-01-30","email":"pedro.huaman@correo.pe","telefono":"955444333","ingresoMensual":2500,"monto":5000,"plazoMeses":24,"cuentaCCI":"00219399988877766655"}
```

`DecisionScore` va por la primera rama → `MarcarRechazada` → `NotificarRechazo` → `<exit>`. Estado `RECHAZADA`, instancia `TERMINADA`.

### Escenario 4 · Identidad inválida

`POST /api/solicitudes` con un DNI que no está en RENIEC, por ejemplo `12345678`:

```json
{"dni":"12345678","nombres":"Luis","apellidos":"Gómez Pérez","fechaNacimiento":"1990-01-01","email":"luis.gomez@correo.pe","telefono":"944555666","ingresoMensual":4000,"monto":2000,"plazoMeses":12,"cuentaCCI":"00219300011122233344"}
```

`IdentidadValida` es verdadera (identidad = false) → `MarcarRechazadaPorIdentidad` → `NotificarRechazoIdentidad` → `<exit>`.

### Extra · Manejador de fallos

Con una solicitud en curso, detén el servicio SOAP justo antes de `ConsultarHistorial`: el `<invoke>` falla, el `<catchAll>` del `<scope>` `EvaluarRiesgo` lo captura y asigna la decisión REVISAR, así que la solicitud pasa al analista en vez de caerse.

### Probar el proceso directamente en SoapUI

El proceso también es un servicio SOAP. En SoapUI crea un proyecto con `http://localhost:8083/ws/proceso.wsdl` y envía `iniciarSolicitud`. Ojo: así la solicitud no existe en la BD de la API REST, por lo que el proceso fallará al actualizar su estado. Para la demo completa entra siempre por la API REST.

## Traza en memoria

El motor no usa base de datos. La traza de cada instancia y de sus actividades se guarda en memoria (clase `RegistroEjecucion`) solo para consultarla desde Postman, así que se borra al reiniciar el motor. Los datos del negocio (solicitudes, contratos y notificaciones) están en la base H2 de la API REST.

## Alcance del motor

Es un motor BPEL propio y didáctico: interpreta el `.bpel` real, pero solo las actividades que usa este proceso: `sequence`, `receive`, `reply`, `assign/copy`, `invoke`, `if/elseif/else`, `flow`, `scope` con `faultHandlers` (`catch`/`catchAll`), `exit` y `empty`. Las expresiones son XPath 1.0, como define el estándar. Las instancias corren en memoria: si el motor se reinicia, las que estaban esperando se pierden, y sus solicitudes tienen que registrarse de nuevo. Un motor de producción, como Apache ODE u Oracle SOA Suite, las guardaría para retomarlas.

## Estructura

```
bpel/
├── pom.xml
└── src/main/
    ├── java/pe/credifacil/bpel/
    │   ├── motor/          # Motor, Ejecutor (actividades), EvaluadorXPath, CatalogoWsdl, InvocadorServicios (SOAP/REST)
    │   ├── persistencia/   # RegistroEjecucion (traza de instancias y actividades en memoria)
    │   └── web/            # ProcesoSoapController (/ws/proceso) y TrazaController (/api, traza en JSON)
    └── resources/
        ├── proceso/
        │   ├── ProcesoPrestamo.bpel
        │   ├── deploy.xml
        │   └── wsdl/       # ProcesoPrestamo.wsdl, ApiRest.wsdl y WSDL de los servicios SOAP
        └── application.properties
```
