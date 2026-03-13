package com.pankaj.dpiengine.rule;

import java.time.Instant;
import java.util.UUID;

public record RuleRecord(
        UUID id,
        RuleType type,
        String value,
        boolean enabled,
        String description,
        Instant createdAt,
        Instant updatedAt
) {
}
