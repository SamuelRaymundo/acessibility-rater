package com.example.acessibilityrater.dto;

import java.util.List;

public record AuditResult(
        AuditSummary summary,
        List<Violation> details
) {}