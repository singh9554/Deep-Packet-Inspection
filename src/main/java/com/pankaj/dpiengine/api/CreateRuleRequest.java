package com.pankaj.dpiengine.api;

import com.pankaj.dpiengine.rule.RuleType;

public record CreateRuleRequest(
        RuleType type,
        String value,
        String description
) {
}
