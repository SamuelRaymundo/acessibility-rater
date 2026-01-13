package com.example.acessibilityrater.engine;

import com.example.acessibilityrater.dto.AuditResult;
import com.example.acessibilityrater.dto.AuditSummary;
import com.example.acessibilityrater.dto.Violation;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentCatalog;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.common.PDMetadata;
import org.apache.pdfbox.pdmodel.interactive.viewerpreferences.PDViewerPreferences;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class PdfAuditEngine {

    private static final Logger logger = LoggerFactory.getLogger(PdfAuditEngine.class);

    public AuditResult runAudit(String filePath) {
        logger.info("Iniciando auditoria de PDF para: {}", filePath);
        List<Violation> violations = new ArrayList<>();

        File file = new File(filePath);

        try (PDDocument document = Loader.loadPDF(file)) {

            checkTitle(document, violations);

            checkTags(document, violations);

            checkLanguage(document, violations);

        } catch (IOException e) {
            logger.error("Erro ao ler arquivo PDF: {}", filePath, e);
            violations.add(new Violation(
                    "pdf-io-error",
                    "Não foi possível abrir o arquivo PDF. Verifique se o caminho está correto ou se o arquivo está corrompido.",
                    "critical",
                    "https://helpx.adobe.com/acrobat/using/creating-pdf-accessibility.html",
                    List.of(e.getMessage())
            ));
        }

        String status = violations.isEmpty() ? "PASS" : "FAIL";

        AuditSummary summary = new AuditSummary(
                file.getName(),
                LocalDateTime.now().toString(),
                violations.size(),
                status
        );

        return new AuditResult(summary, violations);
    }

    private void checkTitle(PDDocument doc, List<Violation> violations) {
        PDDocumentInformation info = doc.getDocumentInformation();
        String title = info.getTitle();

        if (title == null || title.trim().isEmpty()) {
            violations.add(new Violation(
                    "pdf-title-missing",
                    "O documento PDF não possui um Título definido nos metadados.",
                    "serious",
                    "https://www.w3.org/TR/WCAG20-TECHS/PDF18.html",
                    List.of("Metadata: Title")
            ));
        }

        // Verifica se a flag "DisplayDocTitle" está ativa
        PDViewerPreferences prefs = doc.getDocumentCatalog().getViewerPreferences();
        if (prefs == null || !prefs.displayDocTitle()) {
            violations.add(new Violation(
                    "pdf-display-title",
                    "O documento não está configurado para exibir o Título na janela (DisplayDocTitle ausente).",
                    "minor",
                    "https://www.w3.org/TR/WCAG20-TECHS/PDF18.html",
                    List.of("ViewerPreferences")
            ));
        }
    }

    private void checkTags(PDDocument doc, List<Violation> violations) {
        PDDocumentCatalog catalog = doc.getDocumentCatalog();
        boolean isTagged = catalog.getMarkInfo() != null && catalog.getMarkInfo().isMarked();

        if (!isTagged) {
            violations.add(new Violation(
                    "pdf-not-tagged",
                    "O PDF não é 'Tagged' (não possui estrutura de tags). Leitores de tela não conseguirão ler a ordem correta.",
                    "critical",
                    "https://www.w3.org/TR/WCAG20-TECHS/PDF.html",
                    List.of("StructTreeRoot")
            ));
        }
    }

    private void checkLanguage(PDDocument doc, List<Violation> violations) {
        PDDocumentCatalog catalog = doc.getDocumentCatalog();
        String lang = catalog.getLanguage();

        if (lang == null || lang.trim().isEmpty()) {
            violations.add(new Violation(
                    "pdf-lang-missing",
                    "O idioma principal do documento não foi definido.",
                    "serious",
                    "https://www.w3.org/TR/WCAG20-TECHS/PDF16.html",
                    List.of("Catalog: Lang")
            ));
        }
    }
}