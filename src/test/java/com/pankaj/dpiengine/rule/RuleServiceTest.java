package com.pankaj.dpiengine.rule;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RuleServiceTest {

    private final RuleService ruleService = new RuleService();

    @Test
    void snapshotsNormalizedRules() {
        ruleService.createRule(RuleType.APP, "youtube", "block youtube");
        ruleService.createRule(RuleType.DOMAIN, "FaceBook", "block domain");
        ruleService.createRule(RuleType.IP, "10.0.0.1", "block source");

        RuleSnapshot snapshot = ruleService.snapshotActiveRules();

        assertThat(snapshot.isAppBlocked(AppType.YOUTUBE)).isTrue();
        assertThat(snapshot.isDomainBlocked("www.facebook.com")).isTrue();
        assertThat(snapshot.isIpBlocked("10.0.0.1")).isTrue();
    }
}
