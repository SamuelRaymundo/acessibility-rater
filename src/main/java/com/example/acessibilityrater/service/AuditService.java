package com.example.acessibilityrater.service;

import com.deque.html.axecore.results.Results;
import com.deque.html.axecore.selenium.AxeBuilder;
import com.example.acessibilityrater.dto.AuditResult;
import com.example.acessibilityrater.dto.AuditSummary;
import com.example.acessibilityrater.dto.Violation;
import com.example.acessibilityrater.engine.PdfAuditEngine; // IMPORTANTE
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.springframework.stereotype.Service;

import java.io.File;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class AuditService {

    private final PdfAuditEngine pdfAuditEngine;
    public AuditService(PdfAuditEngine pdfAuditEngine) {
        this.pdfAuditEngine = pdfAuditEngine;
    }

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
        String fileName = file.getName().toLowerCase();

        if (fileName.endsWith(".pdf")) {
            return pdfAuditEngine.runAudit(file.getAbsolutePath());
        }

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
        System.setProperty("webdriver.chrome.driver", "/usr/bin/chromedriver");
        ChromeOptions options = new ChromeOptions();
        options.setBinary("/usr/bin/chromium");
        options.addArguments("--headless=new");
        options.addArguments("--no-sandbox");
        options.addArguments("--disable-dev-shm-usage");
        options.addArguments("--disable-gpu");
        options.addArguments("--remote-allow-origins=*");
        options.addArguments("--window-size=1920,1080");
        options.addArguments("--allow-file-access-from-files");
        return new ChromeDriver(options);
    }

    private AuditResult runAxeAudit(WebDriver driver, String targetName) {
        AxeBuilder builder = new AxeBuilder();
        Results results = builder.analyze(driver);
        List<Violation> violations = mapAxeViolations(results);

        String timestamp = LocalDateTime.now().toString();
        String status = violations.isEmpty() ? "PASS" : "FAIL";
        return new AuditResult(new AuditSummary(targetName, timestamp, violations.size(), status), violations);
    }

    private List<Violation> mapAxeViolations(Results results) {
        if (results.getViolations() == null) return Collections.emptyList();
        return results.getViolations().stream()
                .map(rule -> new Violation(
                        rule.getId(),
                        rule.getDescription(),
                        rule.getImpact(),
                        rule.getHelpUrl(),
                        rule.getNodes().stream().map(n -> n.getHtml()).collect(Collectors.toList())
                )).collect(Collectors.toList());
    }
}