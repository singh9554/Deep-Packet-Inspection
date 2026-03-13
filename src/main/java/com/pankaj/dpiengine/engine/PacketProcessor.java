package com.pankaj.dpiengine.engine;

import com.pankaj.dpiengine.config.EngineProperties;
import com.pankaj.dpiengine.parser.HttpHostExtractor;
import com.pankaj.dpiengine.parser.ParsedPacket;
import com.pankaj.dpiengine.parser.TlsSniExtractor;
import com.pankaj.dpiengine.pcap.RawPcapPacket;
import com.pankaj.dpiengine.report.DetectedDomain;
import com.pankaj.dpiengine.rule.AppType;
import com.pankaj.dpiengine.rule.RuleSnapshot;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class PacketProcessor {

    private final AppClassifier appClassifier;
    private final TlsSniExtractor tlsSniExtractor;
    private final HttpHostExtractor httpHostExtractor;
    private final EngineProperties engineProperties;

    public PacketProcessor(
            AppClassifier appClassifier,
            EngineProperties engineProperties
    ) {
        this.appClassifier = appClassifier;
        this.engineProperties = engineProperties;
        this.tlsSniExtractor = new TlsSniExtractor();
        this.httpHostExtractor = new HttpHostExtractor();
    }

    public PacketDecision process(
            RawPcapPacket rawPacket,
            ParsedPacket parsedPacket,
            FlowTableContext context,
        RuleSnapshot rules
    ) {
        if (!parsedPacket.supportsFlowTracking()) {
            return PacketDecision.allow();
        }

        FlowKey flowKey = FlowKey.fromPacket(parsedPacket);
        FlowState flow = context.flows().computeIfAbsent(flowKey, ignored -> new FlowState(parsedPacket));
        flow.incrementPacketCount();
        flow.applyBaseApp(appClassifier.classifyBaseApp(parsedPacket));

        if (flow.blocked()) {
            return PacketDecision.block();
        }

        if (!flow.ipRuleEvaluated()) {
            flow.markIpRuleEvaluated();
            if (rules.isIpBlocked(flow.initiatorIpText())) {
                flow.markBlocked();
                return PacketDecision.block();
            }
        }

        inspectClientPayload(rawPacket, parsedPacket, flow, context);

        if (rules.isAppBlocked(flow.appType())) {
            flow.markBlocked();
            return PacketDecision.block();
        }
        if (flow.detectedHost() != null && rules.isDomainBlocked(flow.detectedHost())) {
            flow.markBlocked();
            return PacketDecision.block();
        }
        return PacketDecision.allow();
    }

    private void inspectClientPayload(
            RawPcapPacket rawPacket,
            ParsedPacket parsedPacket,
            FlowState flow,
            FlowTableContext context
    ) {
        if (!parsedPacket.tcp() || parsedPacket.payloadLength() <= 0 || !flow.isInitiatorPacket(parsedPacket)
                || flow.inspectionComplete()) {
            return;
        }

        flow.appendClientPayload(rawPacket.data(), parsedPacket.payloadOffset(), parsedPacket.payloadLength(),
                engineProperties.getClientPayloadCap());
        byte[] payload = flow.bufferedPayloadSnapshot();

        Optional<String> detectedHost = Optional.empty();
        AppType baseApp = flow.appType();
        if (baseApp == AppType.HTTPS || parsedPacket.sourcePort() == 443 || parsedPacket.destinationPort() == 443) {
            detectedHost = tlsSniExtractor.extract(payload);
        }
        if (detectedHost.isEmpty()
                && (baseApp == AppType.HTTP || parsedPacket.sourcePort() == 80 || parsedPacket.destinationPort() == 80)) {
            detectedHost = httpHostExtractor.extract(payload);
        }

        detectedHost.map(appClassifier::normalizeHost).ifPresent(host -> {
            AppType detectedApp = appClassifier.classifyHost(host, flow.appType());
            flow.setDetectedHost(host, detectedApp);
            context.detectedDomains().add(new DetectedDomain(host, detectedApp.displayName()));
        });
    }
}
