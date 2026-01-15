package com.example.acessibilityrater.controller;

import com.example.acessibilityrater.dto.AuditResult;
import com.example.acessibilityrater.dto.UrlRequest;
import com.example.acessibilityrater.service.AuditService;
import com.example.acessibilityrater.service.ReportService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

@RestController
@RequestMapping("/api/audit")
@CrossOrigin(origins = "*")
public class AuditController {

    private final AuditService auditService;
    private final ReportService reportService;

    public AuditController(AuditService auditService, ReportService reportService) {
        this.auditService = auditService;
        this.reportService = reportService;
    }

    @PostMapping("/url")
    public ResponseEntity<?> auditUrl(@RequestBody UrlRequest request,
                                      @RequestParam(value = "format", defaultValue = "json") String format) {
        try {
            AuditResult result = auditService.auditUrl(request.url());
            if ("html".equalsIgnoreCase(format)) {
                return ResponseEntity.ok()
                        .contentType(MediaType.TEXT_HTML)
                        .body(reportService.generateHtmlReport(result));
            }
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().body("Erro: " + e.getMessage());
        }
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> auditFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "format", defaultValue = "json") String format) {
        try {
            String originalName = file.getOriginalFilename();
            String suffix = ".tmp";
            if (originalName != null && originalName.contains(".")) {
                suffix = originalName.substring(originalName.lastIndexOf("."));
            }

            File tempFile = Files.createTempFile("audit-", suffix).toFile();
            file.transferTo(tempFile);

            AuditResult result = auditService.auditFile(tempFile);

            if ("html".equalsIgnoreCase(format)) {
                return ResponseEntity.ok()
                        .contentType(MediaType.TEXT_HTML)
                        .body(reportService.generateHtmlReport(result));
            }
            return ResponseEntity.ok(result);

        } catch (IOException e) {
            return ResponseEntity.internalServerError().body("Erro ao processar arquivo: " + e.getMessage());
        }
    }
}