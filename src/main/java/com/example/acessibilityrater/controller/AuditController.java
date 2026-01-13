package com.example.acessibilityrater.controller;

import com.example.acessibilityrater.dto.AuditResult;
import com.example.acessibilityrater.dto.UrlRequest;
import com.example.acessibilityrater.engine.HtmlAuditEngine;
import com.example.acessibilityrater.engine.PdfAuditEngine;
import com.example.acessibilityrater.service.ReportService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@RestController
@RequestMapping("/api/audit")
public class AuditController {

    private final HtmlAuditEngine htmlEngine;
    private final PdfAuditEngine pdfEngine;
    private final ReportService reportService;

    // Injeção via Construtor (Boa prática do Spring)
    public AuditController(HtmlAuditEngine htmlEngine, PdfAuditEngine pdfEngine, ReportService reportService) {
        this.htmlEngine = htmlEngine;
        this.pdfEngine = pdfEngine;
        this.reportService = reportService;
    }

    /**
     * Endpoint para auditar URLs (Websites).
     * Exemplo: POST /api/audit/url?format=html
     * Body: { "url": "https://google.com" }
     */
    @PostMapping("/url")
    public ResponseEntity<?> auditUrl(@RequestBody UrlRequest request,
                                      @RequestParam(defaultValue = "json") String format) {
        // 1. Executa a auditoria Web
        AuditResult result = htmlEngine.runAudit(request.url());

        // 2. Decide o retorno
        return buildResponse(result, format);
    }

    /**
     * Endpoint para auditar Arquivos (Upload).
     * Suporta .html e .pdf
     * Exemplo: POST /api/audit/upload?format=json
     * Body: Form-Data (key: file)
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> auditFile(@RequestParam("file") MultipartFile file,
                                       @RequestParam(defaultValue = "json") String format) throws IOException {

        // 1. Salva o upload em um arquivo temporário no disco
        File tempFile = saveToTempFile(file);

        try {
            AuditResult result;
            String fileName = file.getOriginalFilename();

            // 2. Roteia para a Engine correta baseada na extensão
            if (fileName != null && fileName.toLowerCase().endsWith(".pdf")) {
                result = pdfEngine.runAudit(tempFile.getAbsolutePath());
            } else {
                // Assume que é HTML
                result = htmlEngine.runAudit(tempFile.getAbsolutePath());
            }

            return buildResponse(result, format);

        } finally {
            // 3. Limpeza: Deleta o arquivo temporário para não encher o disco do servidor
            Files.deleteIfExists(tempFile.toPath());
        }
    }

    // --- Métodos Auxiliares ---

    private ResponseEntity<?> buildResponse(AuditResult result, String format) {
        if ("html".equalsIgnoreCase(format)) {
            // Gera o HTML injetado e retorna com Content-Type text/html
            String htmlReport = reportService.generateHtmlReport(result);
            return ResponseEntity.ok()
                    .contentType(MediaType.TEXT_HTML)
                    .body(htmlReport);
        }
        // Padrão: Retorna o JSON puro
        return ResponseEntity.ok(result);
    }

    private File saveToTempFile(MultipartFile multipartFile) throws IOException {
        // Cria um arquivo vazio na pasta temporária do sistema operacional (ex: /tmp ou C:\Windows\Temp)
        Path tempPath = Files.createTempFile("audit-", multipartFile.getOriginalFilename());
        File tempFile = tempPath.toFile();

        // Copia os bytes do upload para esse arquivo
        multipartFile.transferTo(tempFile);
        return tempFile;
    }
}