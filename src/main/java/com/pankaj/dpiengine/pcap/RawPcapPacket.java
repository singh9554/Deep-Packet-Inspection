package com.pankaj.dpiengine.pcap;

public record RawPcapPacket(PcapPacketHeader header, byte[] data) {
}
