package com.pankaj.dpiengine.engine;

import com.pankaj.dpiengine.report.DetectedDomain;
import com.pankaj.dpiengine.report.DpiReport;
import com.pankaj.dpiengine.report.ThreadStat;
import com.pankaj.dpiengine.rule.AppType;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class ReportAssembler {

    private ReportAssembler() {
    }

    static DpiReport assemble(
            EngineMode engineMode,
            EngineOptions options,
            long totalPackets,
            long totalBytes,
            long tcpPackets,
            long udpPackets,
            long forwardedPackets,
            long droppedPackets,
            long untrackedPackets,
            Instant startedAt,
            Instant completedAt,
            Collection<FlowState> flows,
            Set<DetectedDomain> detectedDomains,
            List<ThreadStat> threadStats
    ) {
        Map<String, Long> breakdown = new LinkedHashMap<>();
        for (AppType appType : AppType.values()) {
            breakdown.put(appType.displayName(), 0L);
        }
        long blockedFlows = 0;
        for (FlowState flow : flows) {
            breakdown.compute(flow.appType().displayName(), (key, value) -> value + flow.packetCount());
            if (flow.blocked()) {
                blockedFlows++;
            }
        }
        breakdown.compute(AppType.UNKNOWN.displayName(), (key, value) -> value + untrackedPackets);
        breakdown.entrySet().removeIf(entry -> entry.getValue() == 0);

        List<DetectedDomain> sortedDomains = detectedDomains.stream()
                .sorted(Comparator.comparing(DetectedDomain::host))
                .toList();

        return new DpiReport(
                engineMode,
                options.loadBalancers(),
                options.workersPerLoadBalancer(),
                totalPackets,
                totalBytes,
                tcpPackets,
                udpPackets,
                forwardedPackets,
                droppedPackets,
                blockedFlows,
                startedAt,
                completedAt,
                Duration.between(startedAt, completedAt),
                breakdown,
                sortedDomains,
                threadStats
        );
    }
}
