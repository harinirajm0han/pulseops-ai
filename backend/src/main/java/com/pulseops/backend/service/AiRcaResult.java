package com.pulseops.backend.service;

import java.util.List;

public record AiRcaResult(
        String probableCause,
        String confidence,
        String summary,
        List<String> recommendations
) {
}
