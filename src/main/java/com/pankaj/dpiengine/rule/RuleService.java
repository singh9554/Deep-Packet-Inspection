package com.pankaj.dpiengine.rule;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

@Service
public class RuleService {

    private final Map<UUID, RuleRecord> rules = new ConcurrentHashMap<>();

    public List<RuleRecord> getAllRules() {
        return rules.values().stream()
                .sorted(Comparator.comparing(RuleRecord::createdAt))
                .toList();
    }

    public RuleRecord createRule(RuleType type, String value, String description) {
        String normalizedValue = normalizeValue(type, value);
        Instant now = Instant.now();
        RuleRecord record = new RuleRecord(
                UUID.randomUUID(),
                type,
                normalizedValue,
                true,
                description == null ? "" : description.trim(),
                now,
                now
        );
        rules.put(record.id(), record);
        return record;
    }

    public RuleRecord updateRule(UUID id, String value, Boolean enabled, String description) {
        RuleRecord current = requireRule(id);
        String nextValue = value == null ? current.value() : normalizeValue(current.type(), value);
        boolean nextEnabled = enabled == null ? current.enabled() : enabled;
        String nextDescription = description == null ? current.description() : description.trim();
        RuleRecord updated = new RuleRecord(
                current.id(),
                current.type(),
                nextValue,
                nextEnabled,
                nextDescription,
                current.createdAt(),
                Instant.now()
        );
        rules.put(id, updated);
        return updated;
    }

    public void deleteRule(UUID id) {
        if (rules.remove(id) == null) {
            throw new IllegalArgumentException("Rule not found: " + id);
        }
    }

    public RuleSnapshot snapshotActiveRules() {
        Set<String> ips = rules.values().stream()
                .filter(RuleRecord::enabled)
                .filter(rule -> rule.type() == RuleType.IP)
                .map(RuleRecord::value)
                .collect(Collectors.toSet());
        Set<AppType> apps = rules.values().stream()
                .filter(RuleRecord::enabled)
                .filter(rule -> rule.type() == RuleType.APP)
                .map(RuleRecord::value)
                .map(AppType::fromValue)
                .collect(Collectors.toSet());
        Set<String> domains = rules.values().stream()
                .filter(RuleRecord::enabled)
                .filter(rule -> rule.type() == RuleType.DOMAIN)
                .map(RuleRecord::value)
                .collect(Collectors.toSet());
        return new RuleSnapshot(ips, apps, domains);
    }

    public List<RuleRecord> replaceAll(List<RuleRecord> replacements) {
        rules.clear();
        List<RuleRecord> sorted = new ArrayList<>(replacements);
        sorted.sort(Comparator.comparing(RuleRecord::createdAt));
        for (RuleRecord replacement : sorted) {
            rules.put(replacement.id(), replacement);
        }
        return getAllRules();
    }

    private RuleRecord requireRule(UUID id) {
        RuleRecord rule = rules.get(id);
        if (rule == null) {
            throw new IllegalArgumentException("Rule not found: " + id);
        }
        return rule;
    }

    private String normalizeValue(RuleType type, String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Rule value must not be blank");
        }
        return switch (type) {
            case IP -> normalizeIpv4(value.trim());
            case APP -> AppType.fromValue(value.trim()).name();
            case DOMAIN -> value.trim().toLowerCase();
        };
    }

    private String normalizeIpv4(String value) {
        try {
            InetAddress address = InetAddress.getByName(value);
            if (!(address instanceof Inet4Address)) {
                throw new IllegalArgumentException("Only IPv4 rules are supported");
            }
            return address.getHostAddress();
        } catch (UnknownHostException exception) {
            throw new IllegalArgumentException("Invalid IPv4 address: " + value, exception);
        }
    }
}
