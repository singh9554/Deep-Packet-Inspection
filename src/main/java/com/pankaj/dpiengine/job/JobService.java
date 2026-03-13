package com.pankaj.dpiengine.job;

import com.pankaj.dpiengine.config.EngineProperties;
import com.pankaj.dpiengine.engine.DpiEngineFactory;
import com.pankaj.dpiengine.engine.DpiProcessingResult;
import com.pankaj.dpiengine.engine.EngineMode;
import com.pankaj.dpiengine.engine.EngineOptions;
import com.pankaj.dpiengine.report.DpiReport;
import com.pankaj.dpiengine.rule.RuleService;
import com.pankaj.dpiengine.storage.FileStorageService;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class JobService {

    private final Map<UUID, ProcessingJob> jobs = new ConcurrentHashMap<>();
    private final FileStorageService fileStorageService;
    private final RuleService ruleService;
    private final DpiEngineFactory dpiEngineFactory;
    private final EngineProperties engineProperties;
    private final Executor jobExecutor;

    public JobService(
            FileStorageService fileStorageService,
            RuleService ruleService,
            DpiEngineFactory dpiEngineFactory,
            EngineProperties engineProperties,
            @Qualifier("jobExecutor") Executor jobExecutor
    ) {
        this.fileStorageService = fileStorageService;
        this.ruleService = ruleService;
        this.dpiEngineFactory = dpiEngineFactory;
        this.engineProperties = engineProperties;
        this.jobExecutor = jobExecutor;
    }

    public ProcessingJob submitJob(
            MultipartFile file,
            EngineMode engineMode,
            Integer loadBalancers,
            Integer workersPerLoadBalancer
    ) {
        validateUpload(file);
        EngineOptions options = normalizeOptions(engineMode, loadBalancers, workersPerLoadBalancer);
        UUID jobId = UUID.randomUUID();
        Path jobDirectory = fileStorageService.createJobDirectory(jobId);
        Path inputPath = jobDirectory.resolve("input.pcap");
        Path outputPath = jobDirectory.resolve("output.pcap");
        Path reportPath = jobDirectory.resolve("report.json");
        fileStorageService.storeInputFile(file, inputPath);

        ProcessingJob job = new ProcessingJob(
                jobId,
                sanitizeFilename(file.getOriginalFilename()),
                options,
                jobDirectory,
                inputPath,
                outputPath,
                reportPath
        );
        jobs.put(jobId, job);

        var ruleSnapshot = ruleService.snapshotActiveRules();
        CompletableFuture.runAsync(() -> processJob(job, ruleSnapshot), jobExecutor);
        return job;
    }

    public ProcessingJob getJob(UUID jobId) {
        ProcessingJob job = jobs.get(jobId);
        if (job == null) {
            throw new JobNotFoundException("Job not found: " + jobId);
        }
        return job;
    }

    public DpiReport getCompletedReport(UUID jobId) {
        ProcessingJob job = getJob(jobId);
        if (job.status() != JobStatus.COMPLETED || job.report() == null) {
            throw new IllegalStateException("Report is not ready for job " + jobId);
        }
        return job.report();
    }

    public Path getCompletedOutput(UUID jobId) {
        ProcessingJob job = getJob(jobId);
        if (job.status() != JobStatus.COMPLETED) {
            throw new IllegalStateException("Output PCAP is not ready for job " + jobId);
        }
        if (!Files.exists(job.outputPath())) {
            throw new IllegalStateException("Output PCAP is missing for job " + jobId);
        }
        return job.outputPath();
    }

    private void processJob(ProcessingJob job, com.pankaj.dpiengine.rule.RuleSnapshot ruleSnapshot) {
        job.markRunning();
        try {
            DpiProcessingResult result = dpiEngineFactory.get(job.engineOptions().engineMode())
                    .process(job.inputPath(), job.outputPath(), ruleSnapshot, job.engineOptions());
            fileStorageService.writeJson(job.reportPath(), result.report());
            job.markCompleted(result.report());
        } catch (RuntimeException exception) {
            job.markFailed(exception.getMessage());
        }
    }

    private EngineOptions normalizeOptions(
            EngineMode engineMode,
            Integer loadBalancers,
            Integer workersPerLoadBalancer
    ) {
        int lbCount = loadBalancers == null ? engineProperties.getDefaultLoadBalancers() : loadBalancers;
        int workerCount = workersPerLoadBalancer == null
                ? engineProperties.getDefaultWorkersPerLoadBalancer()
                : workersPerLoadBalancer;
        if (lbCount < 1 || workerCount < 1) {
            throw new IllegalArgumentException("Load balancer and worker counts must be >= 1");
        }
        if (engineMode == EngineMode.SINGLE) {
            return new EngineOptions(EngineMode.SINGLE, 1, 1);
        }
        return new EngineOptions(EngineMode.MULTI, lbCount, workerCount);
    }

    private void validateUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("PCAP upload must not be empty");
        }
        String filename = sanitizeFilename(file.getOriginalFilename());
        if (!filename.toLowerCase().endsWith(".pcap")) {
            throw new IllegalArgumentException("Only .pcap uploads are supported in v1");
        }
    }

    private String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "input.pcap";
        }
        return Path.of(filename).getFileName().toString();
    }
}
