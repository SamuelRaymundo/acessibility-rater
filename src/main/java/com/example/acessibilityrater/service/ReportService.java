package com.example.acessibilityrater.service;

import com.example.acessibilityrater.dto.AuditResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Service
public class ReportService {

    private final ObjectMapper objectMapper;
    private static final String TEMPLATE_PATH = "report-template.html";
    private static final String PLACEHOLDER = "const REPORT_DATA = null;";

    public ReportService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String generateHtmlReport(AuditResult result) {
        try {
            ClassPathResource resource = new ClassPathResource(TEMPLATE_PATH);
            String templateContent = StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);

            String jsonResult = objectMapper.writeValueAsString(result);

            return templateContent.replace(PLACEHOLDER, "const REPORT_DATA = " + jsonResult + ";");

        } catch (IOException e) {
            throw new RuntimeException("Erro ao gerar relatório visual", e);
        }
    }
}