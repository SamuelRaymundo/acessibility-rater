package com.example.acessibilityrater.engine;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.w3c.dom.ls.LSInput;
import org.w3c.dom.ls.LSResourceResolver;

import javax.xml.XMLConstants;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;
import java.io.InputStream;
import java.io.StringReader;

@Component
public class MathMLValidator {

    private static final Logger logger = LoggerFactory.getLogger(MathMLValidator.class);
    private Validator validator;

    public MathMLValidator() {
        try {
            SchemaFactory factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);

            factory.setResourceResolver(new LocalResourceResolver());

            InputStream xsdStream = new ClassPathResource("xsd/mathml3.xsd").getInputStream();
            Schema schema = factory.newSchema(new StreamSource(xsdStream));

            this.validator = schema.newValidator();
            logger.info("Validador MathML (Offline) inicializado com sucesso.");

        } catch (Exception e) {
            logger.error("ERRO CRÍTICO: Falha ao carregar XSDs do MathML. Verifique src/main/resources/xsd/", e);
        }
    }

    public boolean isValidSyntax(String mathmlContent) {
        if (validator == null) return false;
        try {
            validator.validate(new StreamSource(new StringReader(mathmlContent)));
            return true;
        } catch (Exception e) {
            logger.warn("Erro de Sintaxe MathML detectado: {}", e.getMessage());
            return false;
        }
    }

    private static class LocalResourceResolver implements LSResourceResolver {
        @Override
        public LSInput resolveResource(String type, String namespaceURI, String publicId, String systemId, String baseURI) {
            return new LSInputImpl(systemId);
        }
    }

    private static class LSInputImpl implements LSInput {
        private final String systemId;

        public LSInputImpl(String systemId) {
            this.systemId = systemId.contains("/") ? systemId.substring(systemId.lastIndexOf("/") + 1) : systemId;
        }

        @Override public InputStream getByteStream() {
            try {
                return new ClassPathResource("xsd/" + systemId).getInputStream();
            } catch (Exception e) {
                return null;
            }
        }

        @Override public java.io.Reader getCharacterStream() { return null; }
        @Override public void setCharacterStream(java.io.Reader characterStream) {}
        @Override public void setByteStream(InputStream byteStream) {}
        @Override public String getStringData() { return null; }
        @Override public void setStringData(String stringData) {}
        @Override public String getSystemId() { return systemId; }
        @Override public void setSystemId(String systemId) {}
        @Override public String getPublicId() { return null; }
        @Override public void setPublicId(String publicId) {}
        @Override public String getBaseURI() { return null; }
        @Override public void setBaseURI(String baseURI) {}
        @Override public String getEncoding() { return null; }
        @Override public void setEncoding(String encoding) {}
        @Override public boolean getCertifiedText() { return false; }
        @Override public void setCertifiedText(boolean certifiedText) {}
    }
}