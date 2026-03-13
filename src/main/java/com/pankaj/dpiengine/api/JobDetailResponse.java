package com.pankaj.dpiengine.api;

import com.pankaj.dpiengine.engine.EngineMode;
import com.pankaj.dpiengine.job.JobStatus;
import com.pankaj.dpiengine.job.ProcessingJob;
import com.pankaj.dpiengine.report.DpiReport;
import java.time.Instant;
import java.util.UUID;

public record JobDetailResponse(
        UUID jobId,
        String originalFilename,
        JobStatus status,
        EngineMode engineMode,
        int loadBalancers,
        int workersPerLoadBalancer,
        Instant createdAt,
        Instant startedAt,
        Instant completedAt,
        String errorMessage,
        long totalPackets,
        long totalBytes,
        long tcpPackets,
        long udpPackets,
        long forwardedPackets,
        long droppedPackets
) {

    public static JobDetailResponse from(ProcessingJob job) {
        DpiReport report = job.report();
        return new JobDetailResponse(
                job.id(),
                job.originalFilename(),
                job.status(),
                job.engineOptions().engineMode(),
                job.engineOptions().loadBalancers(),
                job.engineOptions().workersPerLoadBalancer(),
                job.createdAt(),
                job.startedAt(),
                job.completedAt(),
                job.errorMessage(),
                report == null ? 0 : report.totalPackets(),
                report == null ? 0 : report.totalBytes(),
                report == null ? 0 : report.tcpPackets(),
                report == null ? 0 : report.udpPackets(),
                report == null ? 0 : report.forwardedPackets(),
                report == null ? 0 : report.droppedPackets()
        );
    }
}
