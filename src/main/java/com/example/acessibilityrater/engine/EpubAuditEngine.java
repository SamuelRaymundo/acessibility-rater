package com.example.acessibilityrater.engine;

import com.example.acessibilityrater.dto.AuditResult;
import com.example.acessibilityrater.dto.AuditSummary;
import com.example.acessibilityrater.dto.Violation;
import io.documentnode.epub4j.domain.Book;
import io.documentnode.epub4j.epub.EpubReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.FileInputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
public class EpubAuditEngine {

    private static final Logger logger = LoggerFactory.getLogger(EpubAuditEngine.class);

    public AuditResult runAudit(String filePath) {
        logger.info("Iniciando auditoria de EPUB para: {}", filePath);
        List<Violation> violations = new ArrayList<>();
        String filename = filePath;

        try (FileInputStream fs = new FileInputStream(filePath)) {
            EpubReader epubReader = new EpubReader();
            Book book = epubReader.readEpub(fs);

            filename = book.getTitle(); // Tenta pegar o título real

            checkTitle(book, violations);

            checkLanguage(book, violations);

            checkNavigation(book, violations);

        } catch (IOException e) {
            logger.error("Erro ao ler arquivo EPUB: {}", filePath, e);
            violations.add(new Violation(
                    "epub-io-error",
                    "Arquivo EPUB corrompido ou ilegível.",
                    "critical",
                    "https://www.w3.org/publishing/epub3/epub-spec.html",
                    List.of(e.getMessage())
            ));
        }

        String status = violations.isEmpty() ? "PASS" : "FAIL";

        AuditSummary summary = new AuditSummary(
                filename,
                LocalDateTime.now().toString(),
                violations.size(),
                status
        );

        return new AuditResult(summary, violations);
    }

    private void checkTitle(Book book, List<Violation> violations) {
        String title = book.getTitle();
        if (title == null || title.trim().isEmpty() || title.equalsIgnoreCase("Unknown")) {
            violations.add(new Violation(
                    "epub-title-missing",
                    "O EPUB não possui um Título definido nos metadados (Dublin Core).",
                    "serious",
                    "https://www.w3.org/TR/epub-33/#sec-metadata-elem-dc-title",
                    List.of("dc:title")
            ));
        }
    }

    private void checkLanguage(Book book, List<Violation> violations) {
        String language = book.getMetadata().getLanguage();

        if (language == null || language.trim().isEmpty()) {
            violations.add(new Violation(
                    "epub-lang-missing",
                    "O idioma do livro não foi definido.",
                    "serious",
                    "https://www.w3.org/TR/epub-33/#sec-metadata-elem-dc-language",
                    List.of("dc:language")
            ));
        }
    }

    private void checkNavigation(Book book, List<Violation> violations) {
        if (book.getTableOfContents() == null || book.getTableOfContents().size() == 0) {
            violations.add(new Violation(
                    "epub-toc-missing",
                    "O EPUB não possui uma Tabela de Conteúdos (TOC) navegável.",
                    "critical",
                    "https://www.w3.org/TR/epub-33/#sec-nav",
                    List.of("TableOfContents")
            ));
        }
    }
}