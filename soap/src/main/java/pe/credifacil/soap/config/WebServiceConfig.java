package pe.credifacil.soap.config;

import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ws.config.annotation.EnableWs;
import org.springframework.ws.config.annotation.WsConfigurer;
import org.springframework.ws.server.EndpointInterceptor;
import org.springframework.ws.soap.server.endpoint.interceptor.PayloadValidatingInterceptor;
import org.springframework.ws.transport.http.MessageDispatcherServlet;
import org.springframework.ws.wsdl.wsdl11.DefaultWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.springframework.xml.xsd.XsdSchema;

import java.util.List;

/**
 * Publica los 4 servicios SOAP en /ws. Cada servicio tiene su propio WSDL:
 * /ws/identidad.wsdl, /ws/centralRiesgo.wsdl, /ws/evaluacion.wsdl y /ws/desembolso.wsdl
 */
@EnableWs
@Configuration
public class WebServiceConfig implements WsConfigurer {

    private static final String LOCATION = "/ws";

    @Bean
    public ServletRegistrationBean<MessageDispatcherServlet> messageDispatcherServlet(ApplicationContext context) {
        MessageDispatcherServlet servlet = new MessageDispatcherServlet();
        servlet.setApplicationContext(context);
        servlet.setTransformWsdlLocations(true);
        return new ServletRegistrationBean<>(servlet, LOCATION + "/*");
    }

    /** Valida cada petición y respuesta contra su XSD; si no cumple, devuelve un SOAP Fault. */
    @Override
    public void addInterceptors(List<EndpointInterceptor> interceptors) {
        PayloadValidatingInterceptor validator = new PayloadValidatingInterceptor();
        validator.setSchemas(
                new ClassPathResource("xsd/identidad.xsd"),
                new ClassPathResource("xsd/central-riesgo.xsd"),
                new ClassPathResource("xsd/evaluacion.xsd"),
                new ClassPathResource("xsd/desembolso.xsd"));
        validator.setValidateRequest(true);
        validator.setValidateResponse(true);
        try {
            validator.afterPropertiesSet();
        } catch (Exception e) {
            throw new IllegalStateException("No se pudieron cargar los XSD", e);
        }
        interceptors.add(validator);
    }

    // ---------- WSDL de cada servicio ----------

    @Bean(name = "identidad")
    public DefaultWsdl11Definition identidadWsdl() {
        return wsdl("ValidacionIdentidadPort", "http://credifacil.pe/soap/identidad", identidadSchema());
    }

    @Bean(name = "centralRiesgo")
    public DefaultWsdl11Definition centralRiesgoWsdl() {
        return wsdl("CentralRiesgoPort", "http://credifacil.pe/soap/centralriesgo", centralRiesgoSchema());
    }

    @Bean(name = "evaluacion")
    public DefaultWsdl11Definition evaluacionWsdl() {
        return wsdl("EvaluacionCrediticiaPort", "http://credifacil.pe/soap/evaluacion", evaluacionSchema());
    }

    @Bean(name = "desembolso")
    public DefaultWsdl11Definition desembolsoWsdl() {
        return wsdl("DesembolsoPort", "http://credifacil.pe/soap/desembolso", desembolsoSchema());
    }

    @Bean
    public XsdSchema identidadSchema() {
        return new SimpleXsdSchema(new ClassPathResource("xsd/identidad.xsd"));
    }

    @Bean
    public XsdSchema centralRiesgoSchema() {
        return new SimpleXsdSchema(new ClassPathResource("xsd/central-riesgo.xsd"));
    }

    @Bean
    public XsdSchema evaluacionSchema() {
        return new SimpleXsdSchema(new ClassPathResource("xsd/evaluacion.xsd"));
    }

    @Bean
    public XsdSchema desembolsoSchema() {
        return new SimpleXsdSchema(new ClassPathResource("xsd/desembolso.xsd"));
    }

    private DefaultWsdl11Definition wsdl(String portType, String namespace, XsdSchema schema) {
        DefaultWsdl11Definition definicion = new DefaultWsdl11Definition();
        definicion.setPortTypeName(portType);
        definicion.setLocationUri(LOCATION);
        definicion.setTargetNamespace(namespace);
        definicion.setSchema(schema);
        return definicion;
    }
}
