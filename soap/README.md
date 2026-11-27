# CrediFácil – Servicios SOAP

Servicios SOAP que orquestará el proceso BPEL. Están hechos con **Java 21 + Spring Boot 3.5 + Spring Web Services**, con enfoque *contract-first*: primero se escribe el XSD y de él salen las clases Java (JAXB) y el WSDL.

Los sistemas externos (RENIEC, central de riesgos y banco) están **simulados** con datos en memoria, como indica el alcance del proyecto.

## Servicios y WSDL

Todos responden en `http://localhost:8081/ws`. Cada uno publica su propio WSDL:

| Servicio | Operación | WSDL | Tarea BPMN |
| --- | --- | --- | --- |
| ValidacionIdentidadService | `validarIdentidad` | http://localhost:8081/ws/identidad.wsdl | Validar identidad |
| CentralRiesgoService | `consultarHistorial` | http://localhost:8081/ws/centralRiesgo.wsdl | Consultar central de riesgos |
| EvaluacionCrediticiaService | `calcularScore` | http://localhost:8081/ws/evaluacion.wsdl | Calcular score crediticio |
| DesembolsoService | `registrarDesembolso` | http://localhost:8081/ws/desembolso.wsdl | Desembolsar préstamo |

`ProcesoPrestamoService` (`iniciarSolicitud`) no está aquí porque es el propio proceso BPEL.

## Cómo ejecutarlo

Requisito: JDK 21. No hace falta instalar Maven; el proyecto trae Maven Wrapper.

```bash
cd soap
./mvnw spring-boot:run          # Windows: mvnw.cmd spring-boot:run
```

O como JAR:

```bash
./mvnw package
java -jar target/credifacil-soap-1.0.0.jar
```

Para comprobar que está arriba, abre http://localhost:8081/ws/identidad.wsdl en el navegador.

## Cómo probarlo con SoapUI

Con el servicio levantado:

1. En SoapUI: **File → New SOAP Project**.
2. En **Initial WSDL** pega `http://localhost:8081/ws/identidad.wsdl`, deja marcada la opción **Create Requests** y pulsa **OK**.
3. Agrega los otros servicios: clic derecho en el proyecto → **Add WSDL** con `centralRiesgo.wsdl`, `evaluacion.wsdl` y `desembolso.wsdl`.
4. Abre la petición **Request 1** de la operación, reemplaza los `?` por los datos de prueba (tabla de abajo) y pulsa ▶ (Submit).

Si los datos no cumplen el XSD o una regla de negocio, la respuesta es un SOAP Fault. Los desembolsos se guardan en memoria; reinicia el servicio para empezar de cero.

## Datos simulados

| DNI | Persona (RENIEC) | Central de riesgos |
| --- | --- | --- |
| 45678912 | Juan Carlos Pérez García, 14/05/1990 | NORMAL, deuda S/ 2 500, 1 entidad |
| 71234567 | María Elena López Torres, 02/11/1995 | CPP, deuda S/ 8 000, 2 entidades, 15 días de mora |
| 40123456 | Carlos Alberto Ramírez Soto, 20/03/1985 | DEFICIENTE, deuda S/ 15 000, 3 entidades, 75 días de mora |
| 47896541 | Ana Lucía Quispe Mamani, 08/07/1992 | NORMAL, sin deudas |
| 43219876 | Pedro José Huamán Rojas, 30/01/1978 | PÉRDIDA, deuda S/ 32 000, 4 entidades, 400 días de mora |
| 41526374 | Rosa María Flores Díaz, 12/04/1993 | Sin registros (NORMAL, sin deudas). Se usa en la demo de aprobación automática del BPEL |

Cualquier otro DNI no existe en RENIEC y, en la central de riesgos, sale NORMAL y sin deudas.

**Desembolso:** un CCI que empieza con `000` se trata como cuenta inexistente y devuelve `RECHAZADO`. Si se envía dos veces el mismo `idPrestamo`, devuelve la misma operación y no paga dos veces.

## Reglas del score

Son valores de ejemplo; el grupo puede ajustarlos en `EvaluacionCrediticiaService`.

1. Se parte de 1000 puntos.
2. Se descuenta por calificación SBS: CPP −200, DEFICIENTE −400, DUDOSO −600, PÉRDIDA −800.
3. Se calcula qué parte del ingreso se iría en deudas: la cuota del nuevo préstamo (TEA de referencia 35 %) más el 5 % de la deuda actual. Si supera el 20 % se descuentan 50 puntos; el 30 %, 120; el 40 %, 250; el 50 %, 400.
4. Nivel de riesgo: 700 o más → BAJO; de 500 a 699 → MEDIO; menos de 500 → ALTO.
5. Decisión: ALTO, DUDOSO o PÉRDIDA → `RECHAZAR`; MEDIO → `REVISAR`; BAJO con monto mayor a S/ 5 000 → `REVISAR`; BAJO → `APROBAR`.

## Errores

Se devuelven como **SOAP Fault** de tipo `Client`:

- Si la petición no cumple el XSD (por ejemplo, un DNI de 7 dígitos), el fault dice `Validation error` y detalla el campo.
- Si cumple el XSD pero no las reglas de negocio (plazo fuera de 6–36 meses, moneda distinta de PEN, etc.), el fault trae el mensaje de la regla.

## Estructura

```
soap/
├── pom.xml
└── src/main/
    ├── resources/xsd/          # contratos: identidad, central-riesgo, evaluacion, desembolso
    └── java/pe/credifacil/soap/
        ├── config/             # publica los WSDL y valida contra los XSD
        ├── endpoint/           # un endpoint por operación
        ├── service/            # lógica simulada
        └── exception/          # errores de negocio → SOAP Fault
```
