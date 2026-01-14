package com.example.acessibilityrater.service;

import com.example.acessibilityrater.dto.AuditResult;
import com.example.acessibilityrater.dto.AuditSummary;
import com.example.acessibilityrater.dto.Violation;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AuditService {

    private static final String AXE_URL = "https://cdnjs.cloudflare.com/ajax/libs/axe-core/4.7.0/axe.min.js";
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AuditResult auditUrl(String url) {
        WebDriver driver = setupDriver();
        try {
            driver.get(url);
            Thread.sleep(2000);
            return runAxeAudit(driver, url);
        } catch (Exception e) {
            throw new RuntimeException("Erro ao auditar URL: " + e.getMessage(), e);
        } finally {
            if (driver != null) driver.quit();
        }
    }

    public AuditResult auditFile(File file) {
        WebDriver driver = setupDriver();
        try {
            String fileUrl = file.toURI().toURL().toString();
            driver.get(fileUrl);
            Thread.sleep(1000);
            return runAxeAudit(driver, file.getName());
        } catch (Exception e) {
            throw new RuntimeException("Erro ao auditar arquivo: " + e.getMessage(), e);
        } finally {
            if (driver != null) driver.quit();
        }
    }

    private WebDriver setupDriver() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--headless", "--no-sandbox", "--disable-dev-shm-usage", "--remote-allow-origins=*", "--window-size=1920,1080");
        return new ChromeDriver(options);
    }

    private AuditResult runAxeAudit(WebDriver driver, String targetName) throws Exception {
        JavascriptExecutor js = (JavascriptExecutor) driver;

        String axeScript = fetchAxeScript();
        js.executeScript(axeScript);


        String resultJson = (String) js.executeAsyncScript(
                "var callback = arguments[arguments.length - 1];" +
                        "axe.run().then(results => callback(JSON.stringify(results)));"
        );

        JsonNode rootNode = objectMapper.readTree(resultJson);
        JsonNode violationsNode = rootNode.path("violations");

        List<Violation> violations = new ArrayList<>();
        if (violationsNode.isArray()) {
            for (JsonNode node : violationsNode) {

                String id = node.path("id").asText();
                String description = node.path("description").asText();
                String impact = node.path("impact").asText();
                String helpUrl = node.path("helpUrl").asText();

                List<String> elements = new ArrayList<>();
                node.path("nodes").forEach(n -> elements.add(n.path("html").asText()));

                violations.add(new Violation(id, description, impact, helpUrl, elements));
            }
        }


        String timestamp = LocalDateTime.now().toString();
        String status = violations.isEmpty() ? "PASS" : "FAIL";

        AuditSummary summary = new AuditSummary(targetName, timestamp, violations.size(), status);

        return new AuditResult(summary, violations);
    }

    private String fetchAxeScript() {
        try {
            URL url = new URL(AXE_URL);
            HttpURLConnection con = (HttpURLConnection) url.openConnection();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(con.getInputStream()))) {
                return reader.lines().collect(Collectors.joining("\n"));
            }
        } catch (Exception e) {
            throw new RuntimeException("Falha ao baixar script do Axe", e);
        }
    }
}