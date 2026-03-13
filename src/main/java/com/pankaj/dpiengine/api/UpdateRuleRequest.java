package com.pankaj.dpiengine.api;

public record UpdateRuleRequest(
        String value,
        Boolean enabled,
        String description
) {
}
