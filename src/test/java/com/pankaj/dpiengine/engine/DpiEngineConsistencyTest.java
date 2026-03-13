package com.pankaj.dpiengine.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.pankaj.dpiengine.config.EngineProperties;
import com.pankaj.dpiengine.rule.RuleService;
import com.pankaj.dpiengine.rule.RuleSnapshot;
import com.pankaj.dpiengine.rule.RuleType;
import com.pankaj.dpiengine.support.TestPcapFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DpiEngineConsistencyTest {

    @TempDir
    Path tempDir;

    @Test
    void singleAndParallelEnginesProduceSameDecisionsAndOutput() throws Exception {
        Path input = TestPcapFactory.writePcap(
                tempDir.resolve("input.pcap"),
                List.of(
                        TestPcapFactory.tcpPacket("10.0.0.1", 50000, "142.250.1.1", 443,
                                TestPcapFactory.tlsClientHello("www.youtube.com")),
                        TestPcapFactory.tcpPacket("10.0.0.1", 50000, "142.250.1.1", 443, new byte[]{1, 2, 3}),
                        TestPcapFactory.tcpPacket("10.0.0.2", 51000, "140.82.121.3", 80,
                                TestPcapFactory.httpGet("github.com")),
                        TestPcapFactory.udpPacket("10.0.0.3", 53000, "8.8.8.8", 53, new byte[]{0x12, 0x34})
                )
        );

        RuleService ruleService = new RuleService();
        ruleService.createRule(RuleType.APP, "YOUTUBE", "block app");
        RuleSnapshot rules = ruleService.snapshotActiveRules();

        EngineProperties properties = new EngineProperties();
        PacketProcessor processor = new PacketProcessor(new AppClassifier(), properties);
        SingleThreadDpiEngine single = new SingleThreadDpiEngine(processor);
        ParallelDpiEngine parallel = new ParallelDpiEngine(processor, properties);

        Path singleOutput = tempDir.resolve("single-output.pcap");
        Path multiOutput = tempDir.resolve("multi-output.pcap");

        DpiProcessingResult singleResult = single.process(input, singleOutput, rules, new EngineOptions(EngineMode.SINGLE, 1, 1));
        DpiProcessingResult multiResult = parallel.process(input, multiOutput, rules, new EngineOptions(EngineMode.MULTI, 2, 2));

        assertThat(singleResult.report().droppedPackets()).isEqualTo(2);
        assertThat(singleResult.report().forwardedPackets()).isEqualTo(2);
        assertThat(singleResult.report().applicationBreakdown())
                .containsEntry("YouTube", 2L)
                .containsEntry("GitHub", 1L)
                .containsEntry("DNS", 1L);
        assertThat(multiResult.report().droppedPackets()).isEqualTo(singleResult.report().droppedPackets());
        assertThat(multiResult.report().forwardedPackets()).isEqualTo(singleResult.report().forwardedPackets());
        assertThat(multiResult.report().applicationBreakdown()).isEqualTo(singleResult.report().applicationBreakdown());
        assertThat(Files.readAllBytes(multiOutput)).isEqualTo(Files.readAllBytes(singleOutput));
    }
}
