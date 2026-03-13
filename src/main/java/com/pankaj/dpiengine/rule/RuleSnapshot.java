package com.pankaj.dpiengine.rule;

import java.util.Collections;
import java.util.Set;

public record RuleSnapshot(
        Set<String> blockedIps,
        Set<AppType> blockedApps,
        Set<String> blockedDomains
) {

    public static RuleSnapshot empty() {
        return new RuleSnapshot(Set.of(), Set.of(), Set.of());
    }

    public RuleSnapshot {
        blockedIps = Collections.unmodifiableSet(blockedIps);
        blockedApps = Collections.unmodifiableSet(blockedApps);
        blockedDomains = Collections.unmodifiableSet(blockedDomains);
    }

    public boolean isIpBlocked(String ipAddress) {
        return blockedIps.contains(ipAddress);
    }

    public boolean isAppBlocked(AppType appType) {
        return blockedApps.contains(appType);
    }

    public boolean isDomainBlocked(String host) {
        String normalized = host == null ? "" : host.toLowerCase();
        return blockedDomains.stream().anyMatch(normalized::contains);
    }
}
