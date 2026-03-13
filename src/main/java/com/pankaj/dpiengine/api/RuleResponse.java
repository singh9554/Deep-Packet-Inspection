package com.pankaj.dpiengine.api;

import com.pankaj.dpiengine.rule.RuleRecord;
import java.time.Instant;
import java.util.UUID;

public record RuleResponse(
        UUID id,
        String type,
        String value,
        boolean enabled,
        String description,
        Instant createdAt,
        Instant updatedAt
) {

    public static RuleResponse from(RuleRecord record) {
        return new RuleResponse(
                record.id(),
                record.type().name(),
                record.value(),
                record.enabled(),
                record.description(),
                record.createdAt(),
                record.updatedAt()
        );
    }
}
