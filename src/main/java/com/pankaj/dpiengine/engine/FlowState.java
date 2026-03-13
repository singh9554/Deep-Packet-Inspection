package com.pankaj.dpiengine.engine;

import com.pankaj.dpiengine.parser.PacketParser;
import com.pankaj.dpiengine.parser.ParsedPacket;
import com.pankaj.dpiengine.rule.AppType;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;

public class FlowState {

    private final int initiatorIp;
    private final int initiatorPort;
    private final int responderIp;
    private final int responderPort;
    private final String initiatorIpText;
    private final ByteArrayOutputStream bufferedClientPayload = new ByteArrayOutputStream();

    private AppType appType = AppType.UNKNOWN;
    private String detectedHost;
    private boolean blocked;
    private boolean ipRuleEvaluated;
    private boolean inspectionComplete;
    private long packetCount;

    public FlowState(ParsedPacket firstPacket) {
        this.initiatorIp = firstPacket.sourceIp();
        this.initiatorPort = firstPacket.sourcePort();
        this.responderIp = firstPacket.destinationIp();
        this.responderPort = firstPacket.destinationPort();
        this.initiatorIpText = PacketParser.formatIpv4(firstPacket.sourceIp());
    }

    public int initiatorIp() {
        return initiatorIp;
    }

    public int initiatorPort() {
        return initiatorPort;
    }

    public String initiatorIpText() {
        return initiatorIpText;
    }

    public AppType appType() {
        return appType;
    }

    public String detectedHost() {
        return detectedHost;
    }

    public boolean blocked() {
        return blocked;
    }

    public boolean ipRuleEvaluated() {
        return ipRuleEvaluated;
    }

    public boolean inspectionComplete() {
        return inspectionComplete;
    }

    public long packetCount() {
        return packetCount;
    }

    public void incrementPacketCount() {
        packetCount++;
    }

    public void applyBaseApp(AppType baseApp) {
        if (appType == AppType.UNKNOWN && baseApp != AppType.UNKNOWN) {
            appType = baseApp;
        }
    }

    public boolean isInitiatorPacket(ParsedPacket packet) {
        return packet.sourceIp() == initiatorIp && packet.sourcePort() == initiatorPort
                && packet.destinationIp() == responderIp && packet.destinationPort() == responderPort;
    }

    public void markBlocked() {
        this.blocked = true;
    }

    public void markIpRuleEvaluated() {
        this.ipRuleEvaluated = true;
    }

    public void markInspectionComplete() {
        this.inspectionComplete = true;
    }

    public void setDetectedHost(String detectedHost, AppType detectedApp) {
        this.detectedHost = detectedHost;
        this.appType = detectedApp;
        this.inspectionComplete = true;
    }

    public void appendClientPayload(byte[] packetData, int offset, int length, int cap) {
        if (inspectionComplete || length <= 0) {
            return;
        }
        int remaining = cap - bufferedClientPayload.size();
        if (remaining <= 0) {
            inspectionComplete = true;
            return;
        }
        int bytesToCopy = Math.min(remaining, length);
        bufferedClientPayload.write(packetData, offset, bytesToCopy);
        if (bufferedClientPayload.size() >= cap) {
            inspectionComplete = true;
        }
    }

    public byte[] bufferedPayloadSnapshot() {
        return Arrays.copyOf(bufferedClientPayload.toByteArray(), bufferedClientPayload.size());
    }
}
