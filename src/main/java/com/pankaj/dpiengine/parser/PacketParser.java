package com.pankaj.dpiengine.parser;

import com.pankaj.dpiengine.pcap.PcapFormatException;

public final class PacketParser {

    private static final int ETHERNET_HEADER_LENGTH = 14;
    private static final int ETHER_TYPE_IPV4 = 0x0800;
    private static final int ETHER_TYPE_IPV6 = 0x86dd;
    private static final int PROTOCOL_TCP = 6;
    private static final int PROTOCOL_UDP = 17;

    public ParsedPacket parse(byte[] packetData) {
        if (packetData.length < ETHERNET_HEADER_LENGTH) {
            throw new PcapFormatException("Packet is shorter than the Ethernet header");
        }
        int etherType = readUInt16(packetData, 12);
        if (etherType == ETHER_TYPE_IPV6) {
            throw new PcapFormatException("IPv6 packets are not supported in v1");
        }
        if (etherType != ETHER_TYPE_IPV4) {
            return new ParsedPacket(false, false, false, etherType, 0, 0, 0, 0, 0, 0, 0);
        }

        int ipOffset = ETHERNET_HEADER_LENGTH;
        int version = (packetData[ipOffset] >> 4) & 0x0f;
        if (version != 4) {
            throw new PcapFormatException("Unsupported IP version: " + version);
        }
        int ihl = (packetData[ipOffset] & 0x0f) * 4;
        if (ihl < 20 || packetData.length < ipOffset + ihl) {
            throw new PcapFormatException("Invalid IPv4 header length");
        }

        int protocol = Byte.toUnsignedInt(packetData[ipOffset + 9]);
        int sourceIp = readInt(packetData, ipOffset + 12);
        int destinationIp = readInt(packetData, ipOffset + 16);
        int transportOffset = ipOffset + ihl;

        if (protocol == PROTOCOL_TCP) {
            if (packetData.length < transportOffset + 20) {
                throw new PcapFormatException("TCP header is truncated");
            }
            int sourcePort = readUInt16(packetData, transportOffset);
            int destinationPort = readUInt16(packetData, transportOffset + 2);
            int tcpHeaderLength = ((packetData[transportOffset + 12] >> 4) & 0x0f) * 4;
            if (tcpHeaderLength < 20 || packetData.length < transportOffset + tcpHeaderLength) {
                throw new PcapFormatException("Invalid TCP header length");
            }
            int payloadOffset = transportOffset + tcpHeaderLength;
            int payloadLength = Math.max(0, packetData.length - payloadOffset);
            return new ParsedPacket(true, true, false, etherType, sourceIp, destinationIp, sourcePort, destinationPort,
                    protocol, payloadOffset, payloadLength);
        }

        if (protocol == PROTOCOL_UDP) {
            if (packetData.length < transportOffset + 8) {
                throw new PcapFormatException("UDP header is truncated");
            }
            int sourcePort = readUInt16(packetData, transportOffset);
            int destinationPort = readUInt16(packetData, transportOffset + 2);
            int payloadOffset = transportOffset + 8;
            int payloadLength = Math.max(0, packetData.length - payloadOffset);
            return new ParsedPacket(true, false, true, etherType, sourceIp, destinationIp, sourcePort, destinationPort,
                    protocol, payloadOffset, payloadLength);
        }

        return new ParsedPacket(true, false, false, etherType, sourceIp, destinationIp, 0, 0, protocol, 0, 0);
    }

    public static String formatIpv4(int value) {
        return "%d.%d.%d.%d".formatted(
                (value >>> 24) & 0xff,
                (value >>> 16) & 0xff,
                (value >>> 8) & 0xff,
                value & 0xff
        );
    }

    private static int readUInt16(byte[] data, int offset) {
        return (Byte.toUnsignedInt(data[offset]) << 8) | Byte.toUnsignedInt(data[offset + 1]);
    }

    private static int readInt(byte[] data, int offset) {
        return (Byte.toUnsignedInt(data[offset]) << 24)
                | (Byte.toUnsignedInt(data[offset + 1]) << 16)
                | (Byte.toUnsignedInt(data[offset + 2]) << 8)
                | Byte.toUnsignedInt(data[offset + 3]);
    }
}
