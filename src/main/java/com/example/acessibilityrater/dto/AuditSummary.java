package com.example.acessibilityrater.dto;

public record AuditSummary(
        String url,
        String timestamp,
        int totalViolations,
        String status
) {}