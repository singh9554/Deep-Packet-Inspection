package com.pankaj.dpiengine.report;

import com.pankaj.dpiengine.engine.EngineMode;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public record DpiReport(
        EngineMode engineMode,
        int loadBalancers,
        int workersPerLoadBalancer,
        long totalPackets,
        long totalBytes,
        long tcpPackets,
        long udpPackets,
        long forwardedPackets,
        long droppedPackets,
        long blockedFlows,
        Instant startedAt,
        Instant completedAt,
        Duration duration,
        Map<String, Long> applicationBreakdown,
        List<DetectedDomain> detectedDomains,
        List<ThreadStat> threadStats
) {
}
