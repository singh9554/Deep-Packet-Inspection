package com.pankaj.dpiengine.parser;

public record ParsedPacket(
        boolean ipv4,
        boolean tcp,
        boolean udp,
        int etherType,
        int sourceIp,
        int destinationIp,
        int sourcePort,
        int destinationPort,
        int protocol,
        int payloadOffset,
        int payloadLength
) {

    public boolean supportsFlowTracking() {
        return ipv4 && (tcp || udp);
    }
}
