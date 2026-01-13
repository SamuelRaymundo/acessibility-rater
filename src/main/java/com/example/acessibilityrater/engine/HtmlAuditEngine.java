package com.example.acessibilityrater.engine;

import com.deque.html.axecore.results.Results;
import com.deque.html.axecore.results.Rule;
import com.deque.html.axecore.selenium.AxeBuilder;
import com.example.acessibilityrater.dto.AuditResult;
import com.example.acessibilityrater.dto.AuditSummary;
import com.example.acessibilityrater.dto.Violation;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class HtmlAuditEngine {

    private static final Logger logger = LoggerFactory.getLogger(HtmlAuditEngine.class);

    public AuditResult runAudit(String target) {
        logger.info("Iniciando auditoria Web para: {}", target);

        WebDriver driver = null;

        try {

            driver = createHeadlessDriver();

            String finalUrl = normalizeUrl(target);

            driver.get(finalUrl);

            AxeBuilder builder = new AxeBuilder();

            Results axeResults = builder.analyze(driver);

            return mapToAuditResult(target, axeResults);

        } catch (Exception e) {
            logger.error("Erro fatal durante a auditoria Web", e);
            throw new RuntimeException("Falha ao auditar: " + target, e);
        } finally {

            if (driver != null) {
                driver.quit();
            }
        }
    }

    private WebDriver createHeadlessDriver() {
        ChromeOptions options = new ChromeOptions();


        options.addArguments("--headless=new");
        options.addArguments("--no-sandbox");
        options.addArguments("--disable-dev-shm-usage");
        options.addArguments("--disable-gpu");
        options.addArguments("--remote-allow-origins=*");

        return new ChromeDriver(options);
    }


    private String normalizeUrl(String target) {
        if (target.startsWith("http")) {
            return target;
        }
        Path path = Paths.get(target);
        return path.toUri().toString();
    }

    private AuditResult mapToAuditResult(String originalUrl, Results axeResults) {
        List<Rule> axeViolations = axeResults.getViolations();

        List<Violation> details = axeViolations.stream()
                .map(rule -> new Violation(
                        rule.getId(),
                        rule.getDescription(),
                        rule.getImpact(),
                        rule.getHelpUrl(),
                        rule.getNodes().stream()
                                .map(node -> node.getHtml())
                                .collect(Collectors.toList())
                ))
                .collect(Collectors.toList());

        String status = details.isEmpty() ? "PASS" : "FAIL";

        AuditSummary summary = new AuditSummary(
                originalUrl,
                LocalDateTime.now().toString(),
                details.size(),
                status
        );

        return new AuditResult(summary, details);
    }
}