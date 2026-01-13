package com.example.acessibilityrater.dto;

import java.util.List;

public record Violation(
        String ruleId,
        String description,
        String impact,
        String helpUrl,
        List<String> htmlElements
) {}