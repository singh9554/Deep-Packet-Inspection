package com.pankaj.dpiengine.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pankaj.dpiengine.DpiEngineApplication;
import com.pankaj.dpiengine.job.JobStatus;
import com.pankaj.dpiengine.support.TestPcapFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(classes = DpiEngineApplication.class)
@AutoConfigureMockMvc
class JobsApiIntegrationTest {

    private static Path storageRoot;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeAll
    static void beforeAll() throws Exception {
        storageRoot = Files.createTempDirectory("dpi-engine-api-tests");
    }

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("dpi.storage.root", () -> storageRoot.toString());
    }

    @Test
    void createsRuleRunsAsyncJobAndReturnsReportAndOutput() throws Exception {
        mockMvc.perform(post("/api/v1/rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"APP","value":"YOUTUBE","description":"block youtube"}
                                """))
                .andExpect(status().isCreated());

        byte[] pcapBytes = TestPcapFactory.pcapBytes(List.of(
                TestPcapFactory.tcpPacket("10.0.0.1", 50000, "142.250.1.1", 443,
                        TestPcapFactory.tlsClientHello("www.youtube.com")),
                TestPcapFactory.tcpPacket("10.0.0.2", 51000, "140.82.121.3", 80,
                        TestPcapFactory.httpGet("github.com"))
        ));
        MockMultipartFile multipartFile = new MockMultipartFile(
                "file",
                "capture.pcap",
                MediaType.APPLICATION_OCTET_STREAM_VALUE,
                pcapBytes
        );

        MvcResult createJobResult = mockMvc.perform(multipart("/api/v1/jobs")
                        .file(multipartFile)
                        .param("engineMode", "SINGLE"))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode createJobJson = objectMapper.readTree(createJobResult.getResponse().getContentAsString());
        UUID jobId = UUID.fromString(createJobJson.get("jobId").asText());
        JsonNode finalJob = waitForJobCompletion(jobId);

        assertThat(finalJob.get("status").asText()).isEqualTo(JobStatus.COMPLETED.name());
        assertThat(finalJob.get("droppedPackets").asLong()).isEqualTo(1);

        MvcResult reportResult = mockMvc.perform(get("/api/v1/jobs/{jobId}/report", jobId))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode reportJson = objectMapper.readTree(reportResult.getResponse().getContentAsString());
        assertThat(reportJson.get("applicationBreakdown").get("YouTube").asLong()).isEqualTo(1);

        MvcResult outputResult = mockMvc.perform(get("/api/v1/jobs/{jobId}/output", jobId))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(outputResult.getResponse().getContentAsByteArray().length).isGreaterThan(24);
    }

    @Test
    void rejectsNonPcapUpload() throws Exception {
        MockMultipartFile multipartFile = new MockMultipartFile(
                "file",
                "capture.txt",
                MediaType.TEXT_PLAIN_VALUE,
                "hello".getBytes()
        );

        mockMvc.perform(multipart("/api/v1/jobs")
                        .file(multipartFile)
                        .param("engineMode", "SINGLE"))
                .andExpect(status().isBadRequest());
    }

    private JsonNode waitForJobCompletion(UUID jobId) throws Exception {
        long deadline = System.currentTimeMillis() + 5_000;
        while (System.currentTimeMillis() < deadline) {
            MvcResult result = mockMvc.perform(get("/api/v1/jobs/{jobId}", jobId))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode jobJson = objectMapper.readTree(result.getResponse().getContentAsString());
            String status = jobJson.get("status").asText();
            if (!status.equals(JobStatus.QUEUED.name()) && !status.equals(JobStatus.RUNNING.name())) {
                return jobJson;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Job did not complete in time");
    }
}
