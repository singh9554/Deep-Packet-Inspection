package com.pankaj.dpiengine.api;

import com.pankaj.dpiengine.job.JobStatus;
import java.util.UUID;

public record CreateJobResponse(
        UUID jobId,
        JobStatus status,
        String statusUrl,
        String reportUrl,
        String outputUrl
) {
}
