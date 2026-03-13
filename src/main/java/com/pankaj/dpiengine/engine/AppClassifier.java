package com.pankaj.dpiengine.engine;

import com.pankaj.dpiengine.parser.ParsedPacket;
import com.pankaj.dpiengine.rule.AppType;
import org.springframework.stereotype.Component;

@Component
public class AppClassifier {

    public AppType classifyBaseApp(ParsedPacket packet) {
        if ((packet.sourcePort() == 53 || packet.destinationPort() == 53) && packet.udp()) {
            return AppType.DNS;
        }
        if (packet.sourcePort() == 80 || packet.destinationPort() == 80) {
            return AppType.HTTP;
        }
        if (packet.sourcePort() == 443 || packet.destinationPort() == 443) {
            return AppType.HTTPS;
        }
        return AppType.UNKNOWN;
    }

    public AppType classifyHost(String host, AppType fallback) {
        String normalized = normalizeHost(host);
        if (normalized.contains("youtube")) {
            return AppType.YOUTUBE;
        }
        if (normalized.contains("facebook")) {
            return AppType.FACEBOOK;
        }
        if (normalized.contains("github")) {
            return AppType.GITHUB;
        }
        if (normalized.contains("tiktok")) {
            return AppType.TIKTOK;
        }
        if (normalized.contains("google")) {
            return AppType.GOOGLE;
        }
        return fallback == AppType.UNKNOWN ? AppType.HTTPS : fallback;
    }

    public String normalizeHost(String host) {
        if (host == null) {
            return "";
        }
        String normalized = host.trim().toLowerCase();
        int colonIndex = normalized.indexOf(':');
        if (colonIndex > -1) {
            normalized = normalized.substring(0, colonIndex);
        }
        if (normalized.endsWith(".")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }
}
