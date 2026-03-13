package com.pankaj.dpiengine.engine;

import com.pankaj.dpiengine.parser.ParsedPacket;

public record FlowKey(
        int endpointOneIp,
        int endpointOnePort,
        int endpointTwoIp,
        int endpointTwoPort,
        int protocol
) {

    public static FlowKey fromPacket(ParsedPacket packet) {
        if (compareEndpoints(packet.sourceIp(), packet.sourcePort(), packet.destinationIp(), packet.destinationPort()) <= 0) {
            return new FlowKey(packet.sourceIp(), packet.sourcePort(), packet.destinationIp(), packet.destinationPort(),
                    packet.protocol());
        }
        return new FlowKey(packet.destinationIp(), packet.destinationPort(), packet.sourceIp(), packet.sourcePort(),
                packet.protocol());
    }

    private static int compareEndpoints(int leftIp, int leftPort, int rightIp, int rightPort) {
        int ipComparison = Integer.compareUnsigned(leftIp, rightIp);
        if (ipComparison != 0) {
            return ipComparison;
        }
        return Integer.compareUnsigned(leftPort, rightPort);
    }
}
