package com.pankaj.dpiengine.parser;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

public class HttpHostExtractor {

    public Optional<String> extract(byte[] payload) {
        if (payload.length == 0) {
            return Optional.empty();
        }
        String request = new String(payload, StandardCharsets.US_ASCII);
        if (!looksLikeHttp(request)) {
            return Optional.empty();
        }
        String[] lines = request.split("\\r?\\n");
        for (String line : lines) {
            String lower = line.toLowerCase(Locale.ROOT);
            if (lower.startsWith("host:")) {
                String value = line.substring(5).trim().toLowerCase(Locale.ROOT);
                if (!value.isBlank()) {
                    return Optional.of(value);
                }
            }
        }
        return Optional.empty();
    }

    private boolean looksLikeHttp(String request) {
        return request.startsWith("GET ")
                || request.startsWith("POST ")
                || request.startsWith("PUT ")
                || request.startsWith("DELETE ")
                || request.startsWith("HEAD ")
                || request.startsWith("OPTIONS ")
                || request.startsWith("PATCH ")
                || request.startsWith("CONNECT ");
    }
}
