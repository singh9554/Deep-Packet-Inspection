package com.pankaj.dpiengine.engine;

import com.pankaj.dpiengine.parser.PacketParser;
import com.pankaj.dpiengine.parser.ParsedPacket;
import com.pankaj.dpiengine.pcap.PcapReader;
import com.pankaj.dpiengine.pcap.PcapWriter;
import com.pankaj.dpiengine.pcap.RawPcapPacket;
import com.pankaj.dpiengine.rule.RuleSnapshot;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class SingleThreadDpiEngine implements DpiEngine {

    private final PacketParser packetParser;
    private final PacketProcessor packetProcessor;

    public SingleThreadDpiEngine(PacketProcessor packetProcessor) {
        this.packetParser = new PacketParser();
        this.packetProcessor = packetProcessor;
    }

    @Override
    public EngineMode mode() {
        return EngineMode.SINGLE;
    }

    @Override
    public DpiProcessingResult process(Path inputPath, Path outputPath, RuleSnapshot rules, EngineOptions options) {
        Instant startedAt = Instant.now();
        FlowTableContext context = new FlowTableContext(new HashMap<>());
        long totalPackets = 0;
        long totalBytes = 0;
        long tcpPackets = 0;
        long udpPackets = 0;
        long forwardedPackets = 0;
        long droppedPackets = 0;
        long untrackedPackets = 0;

        try (PcapReader reader = new PcapReader(inputPath);
             PcapWriter writer = new PcapWriter(outputPath, reader.globalHeader())) {
            while (true) {
                RawPcapPacket rawPacket = reader.readNextPacket().orElse(null);
                if (rawPacket == null) {
                    break;
                }
                totalPackets++;
                totalBytes += rawPacket.data().length;
                ParsedPacket parsedPacket = packetParser.parse(rawPacket.data());
                if (parsedPacket.tcp()) {
                    tcpPackets++;
                }
                if (parsedPacket.udp()) {
                    udpPackets++;
                }
                if (!parsedPacket.supportsFlowTracking()) {
                    untrackedPackets++;
                }

                PacketDecision decision = packetProcessor.process(rawPacket, parsedPacket, context, rules);
                if (decision.forward()) {
                    writer.writePacket(rawPacket);
                    forwardedPackets++;
                } else {
                    droppedPackets++;
                }
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to close PCAP resources", exception);
        }

        return new DpiProcessingResult(ReportAssembler.assemble(
                EngineMode.SINGLE,
                options,
                totalPackets,
                totalBytes,
                tcpPackets,
                udpPackets,
                forwardedPackets,
                droppedPackets,
                untrackedPackets,
                startedAt,
                Instant.now(),
                context.flowStates(),
                context.detectedDomains(),
                List.of()
        ));
    }
}
