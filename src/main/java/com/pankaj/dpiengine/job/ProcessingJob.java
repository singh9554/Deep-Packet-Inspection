package com.pankaj.dpiengine.job;

import com.pankaj.dpiengine.engine.EngineOptions;
import com.pankaj.dpiengine.report.DpiReport;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;

public class ProcessingJob {

    private final UUID id;
    private final String originalFilename;
    private final EngineOptions engineOptions;
    private final Path jobDirectory;
    private final Path inputPath;
    private final Path outputPath;
    private final Path reportPath;
    private final Instant createdAt;

    private volatile JobStatus status;
    private volatile Instant startedAt;
    private volatile Instant completedAt;
    private volatile String errorMessage;
    private volatile DpiReport report;

    public ProcessingJob(
            UUID id,
            String originalFilename,
            EngineOptions engineOptions,
            Path jobDirectory,
            Path inputPath,
            Path outputPath,
            Path reportPath
    ) {
        this.id = id;
        this.originalFilename = originalFilename;
        this.engineOptions = engineOptions;
        this.jobDirectory = jobDirectory;
        this.inputPath = inputPath;
        this.outputPath = outputPath;
        this.reportPath = reportPath;
        this.createdAt = Instant.now();
        this.status = JobStatus.QUEUED;
    }

    public UUID id() {
        return id;
    }

    public String originalFilename() {
        return originalFilename;
    }

    public EngineOptions engineOptions() {
        return engineOptions;
    }

    public Path jobDirectory() {
        return jobDirectory;
    }

    public Path inputPath() {
        return inputPath;
    }

    public Path outputPath() {
        return outputPath;
    }

    public Path reportPath() {
        return reportPath;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public JobStatus status() {
        return status;
    }

    public Instant startedAt() {
        return startedAt;
    }

    public Instant completedAt() {
        return completedAt;
    }

    public String errorMessage() {
        return errorMessage;
    }

    public DpiReport report() {
        return report;
    }

    public synchronized void markRunning() {
        this.status = JobStatus.RUNNING;
        this.startedAt = Instant.now();
    }

    public synchronized void markCompleted(DpiReport report) {
        this.report = report;
        this.status = JobStatus.COMPLETED;
        this.completedAt = Instant.now();
    }

    public synchronized void markFailed(String errorMessage) {
        this.errorMessage = errorMessage;
        this.status = JobStatus.FAILED;
        this.completedAt = Instant.now();
    }
}
