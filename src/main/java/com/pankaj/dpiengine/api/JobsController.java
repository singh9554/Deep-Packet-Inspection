package com.pankaj.dpiengine.api;

import com.pankaj.dpiengine.engine.EngineMode;
import com.pankaj.dpiengine.job.JobService;
import com.pankaj.dpiengine.job.ProcessingJob;
import java.nio.file.Path;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/jobs")
public class JobsController {

    private final JobService jobService;

    public JobsController(JobService jobService) {
        this.jobService = jobService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CreateJobResponse submitJob(
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "SINGLE") EngineMode engineMode,
            @RequestParam(required = false) Integer loadBalancers,
            @RequestParam(required = false) Integer workersPerLoadBalancer
    ) {
        ProcessingJob job = jobService.submitJob(file, engineMode, loadBalancers, workersPerLoadBalancer);
        return new CreateJobResponse(
                job.id(),
                job.status(),
                "/api/v1/jobs/" + job.id(),
                "/api/v1/jobs/" + job.id() + "/report",
                "/api/v1/jobs/" + job.id() + "/output"
        );
    }

    @GetMapping("/{jobId}")
    public JobDetailResponse getJob(@PathVariable UUID jobId) {
        return JobDetailResponse.from(jobService.getJob(jobId));
    }

    @GetMapping("/{jobId}/report")
    public Object getReport(@PathVariable UUID jobId) {
        return jobService.getCompletedReport(jobId);
    }

    @GetMapping("/{jobId}/output")
    public ResponseEntity<Resource> downloadOutput(@PathVariable UUID jobId) {
        Path output = jobService.getCompletedOutput(jobId);
        Resource resource = new FileSystemResource(output);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"output.pcap\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(resource);
    }
}
