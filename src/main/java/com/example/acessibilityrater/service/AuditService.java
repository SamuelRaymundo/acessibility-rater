package com.example.acessibilityrater.service;

import com.deque.html.axecore.results.Results;
import com.deque.html.axecore.selenium.AxeBuilder;
import com.example.acessibilityrater.dto.AuditResult;
import com.example.acessibilityrater.dto.AuditSummary;
import com.example.acessibilityrater.dto.Violation;
import com.example.acessibilityrater.engine.MathMLValidator;
import com.example.acessibilityrater.engine.PdfAuditEngine;
import com.example.acessibilityrater.engine.SreCliValidator; 
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class AuditService {

    private static final Logger logger = LoggerFactory.getLogger(AuditService.class);
    private final PdfAuditEngine pdfAuditEngine;
    private final MathMLValidator mathMLValidator;
    private final SreCliValidator sreCliValidator;

    private static final int DRIVER_BATCH_SIZE = 25;

    public AuditService(PdfAuditEngine pdfAuditEngine,
                        MathMLValidator mathMLValidator,
                        SreCliValidator sreCliValidator) {
        this.pdfAuditEngine = pdfAuditEngine;
        this.mathMLValidator = mathMLValidator;
        this.sreCliValidator = sreCliValidator;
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
            quitDriver(driver);
        }
    }

    public AuditResult auditFile(File file) {
        String fileName = file.getName().toLowerCase();

        if (fileName.endsWith(".pdf")) {
            return pdfAuditEngine.runAudit(file.getAbsolutePath());
        }

        if (fileName.endsWith(".epub") || fileName.endsWith(".zip")) {
            return auditEpub(file);
        }

        WebDriver driver = setupDriver();
        try {
            String fileUrl = file.toURI().toURL().toString();
            driver.get(fileUrl);
            Thread.sleep(1000);
            return runAxeAudit(driver, file.getName());
        } catch (Exception e) {
            throw new RuntimeException("Erro ao auditar arquivo HTML: " + e.getMessage(), e);
        } finally {
            quitDriver(driver);
        }
    }


    private AuditResult auditEpub(File epubFile) {
        WebDriver driver = null;
        Path tempDir = null;
        try {
            tempDir = Files.createTempDirectory("epub_extract_");
            unzip(epubFile, tempDir);
            List<File> chapterFiles = findHtmlFiles(tempDir);
            Collections.sort(chapterFiles);

            List<Violation> allViolations = new ArrayList<>();
            logger.info("Iniciando auditoria EPUB. Total de capítulos: {}", chapterFiles.size());

            driver = setupDriver();

            for (int i = 0; i < chapterFiles.size(); i++) {
                File chapter = chapterFiles.get(i);

                if (i > 0 && i % DRIVER_BATCH_SIZE == 0) {
                    logger.info("Reiniciando navegador (Batch {}/{})", i, chapterFiles.size());
                    quitDriver(driver);
                    driver = setupDriver();
                }

                logger.info("Processando capítulo {}/{}: {}", (i + 1), chapterFiles.size(), chapter.getName());

                try {
                    String chapterUrl = chapter.toURI().toURL().toString();
                    driver.get(chapterUrl);

                    AxeBuilder builder = new AxeBuilder();
                    builder.setTimeout(60000);
                    Results results = builder.analyze(driver);

                    List<Violation> chapterViolations = mapAxeViolations(results);
                    for (Violation v : chapterViolations) {
                        allViolations.add(new Violation(v.ruleId(), "[" + chapter.getName() + "] " + v.description(), v.impact(), v.helpUrl(), v.htmlElements()));
                    }

                    List<Violation> mathErrors = auditMathML(driver, chapter.getName());
                    allViolations.addAll(mathErrors);

                } catch (Exception e) {
                    logger.error("Falha no capítulo {}: {}", chapter.getName(), e.getMessage());
                    quitDriver(driver);
                    driver = setupDriver();
                }
            }

            String timestamp = LocalDateTime.now().toString();
            String status = calculateStatus(allViolations);

            return new AuditResult(
                    new AuditSummary(epubFile.getName(), timestamp, allViolations.size(), status),
                    allViolations
            );

        } catch (Exception e) {
            throw new RuntimeException("Erro fatal no EPUB: " + e.getMessage(), e);
        } finally {
            quitDriver(driver);
        }
    }

    private AuditResult runAxeAudit(WebDriver driver, String targetName) {
        AxeBuilder builder = new AxeBuilder();
        Results results = builder.analyze(driver);
        List<Violation> violations = new ArrayList<>(mapAxeViolations(results));

        List<Violation> mathViolations = auditMathML(driver, targetName);
        violations.addAll(mathViolations);

        String timestamp = LocalDateTime.now().toString();
        String status = calculateStatus(violations);

        return new AuditResult(new AuditSummary(targetName, timestamp, violations.size(), status), violations);
    }

    private String calculateStatus(List<Violation> violations) {
        if (violations.isEmpty()) return "PASS";

        boolean hasRealIssues = violations.stream()
                .anyMatch(v -> {
                    String impact = v.impact() != null ? v.impact().toLowerCase() : "";
                    return !impact.equals("minor") && !impact.equals("info");
                });

        return hasRealIssues ? "FAIL" : "PASS";
    }

    private List<Violation> auditMathML(WebDriver driver, String docName) {
        List<Violation> mathViolations = new ArrayList<>();

        List<WebElement> mathElements = driver.findElements(By.tagName("math"));
        if (mathElements.isEmpty()) return mathViolations;

        logger.info("Encontradas {} fórmulas em: {}", mathElements.size(), docName);

        int count = 1;
        for (WebElement mathEl : mathElements) {
            try {
                String outerHTML = mathEl.getAttribute("outerHTML");
                if (!mathMLValidator.isValidSyntax(outerHTML)) {
                    mathViolations.add(new Violation(
                            "mathml-syntax",
                            "[" + docName + "] Erro Sintaxe #" + count,
                            "critical",
                            // LINK CORRIGIDO PARA W3C
                            "https://www.w3.org/TR/MathML3/",
                            List.of(outerHTML)
                    ));
                }
                else {
                    String speech = sreCliValidator.getSpeech(outerHTML);

                    if (speech == null || speech.startsWith("ERR:") || speech.contains("Error")) {
                        mathViolations.add(new Violation(
                                "mathml-semantic-error",
                                "[" + docName + "] Erro SRE #" + count + ": " + speech,
                                "serious",
                                "https://www.w3.org/TR/MathML3/",
                                List.of(outerHTML)
                        ));
                    } else {
                        mathViolations.add(new Violation(
                                "mathml-readable",
                                "✅ Leitura #" + count + ": " + speech,
                                "minor",
                                "https://www.w3.org/TR/MathML3/",
                                List.of(outerHTML)
                        ));
                        logger.info("Fórmula #{} validada: '{}'", count, speech);
                    }
                }
            } catch (Exception e) {
                logger.warn("Erro ao processar fórmula #{}", count, e);
            }
            count++;
        }
        return mathViolations;
    }


    private WebDriver setupDriver() {
        System.setProperty("webdriver.chrome.driver", "/usr/bin/chromedriver");
        ChromeOptions options = new ChromeOptions();
        options.setBinary("/usr/bin/chromium");
        options.setPageLoadStrategy(PageLoadStrategy.EAGER);

        options.addArguments("--headless=new");
        options.addArguments("--no-sandbox");
        options.addArguments("--disable-dev-shm-usage");
        options.addArguments("--disable-gpu");
        options.addArguments("--disable-software-rasterizer");
        options.addArguments("--disable-extensions");
        options.addArguments("--remote-allow-origins=*");
        options.addArguments("--window-size=1920,1080");
        options.addArguments("--allow-file-access-from-files");

        ChromeDriver driver = new ChromeDriver(options);
        driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(60));
        return driver;
    }

    private void quitDriver(WebDriver driver) {
        if (driver != null) {
            try { driver.quit(); } catch (Exception e) {}
        }
    }

    private void unzip(File zipFile, Path destDir) throws IOException {
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile))) {
            ZipEntry zipEntry = zis.getNextEntry();
            while (zipEntry != null) {
                Path newPath = destDir.resolve(zipEntry.getName()).normalize();
                if (!newPath.startsWith(destDir)) throw new IOException("Zip entry violation");
                if (zipEntry.isDirectory()) {
                    Files.createDirectories(newPath);
                } else {
                    if (newPath.getParent() != null) Files.createDirectories(newPath.getParent());
                    try (BufferedOutputStream bos = new BufferedOutputStream(new FileOutputStream(newPath.toFile()))) {
                        zis.transferTo(bos);
                    }
                }
                zipEntry = zis.getNextEntry();
            }
        }
    }

    private List<File> findHtmlFiles(Path startDir) throws IOException {
        List<File> htmlFiles = new ArrayList<>();
        Files.walkFileTree(startDir, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                String name = file.toString().toLowerCase();
                if (name.endsWith(".html") || name.endsWith(".xhtml") || name.endsWith(".htm")) {
                    htmlFiles.add(file.toFile());
                }
                return FileVisitResult.CONTINUE;
            }
        });
        return htmlFiles;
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