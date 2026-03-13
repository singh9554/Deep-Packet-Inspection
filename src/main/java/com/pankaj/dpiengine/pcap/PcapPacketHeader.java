package com.pankaj.dpiengine.pcap;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

public record PcapPacketHeader(
        long timestampSeconds,
        long timestampFraction,
        long includedLength,
        long originalLength,
        byte[] rawBytes
) {

    public static PcapPacketHeader parse(byte[] headerBytes, ByteOrder byteOrder) {
        if (headerBytes.length < 16) {
            throw new PcapFormatException("PCAP packet header is incomplete");
        }
        ByteBuffer buffer = ByteBuffer.wrap(headerBytes).order(byteOrder);
        return new PcapPacketHeader(
                Integer.toUnsignedLong(buffer.getInt()),
                Integer.toUnsignedLong(buffer.getInt()),
                Integer.toUnsignedLong(buffer.getInt()),
                Integer.toUnsignedLong(buffer.getInt()),
                Arrays.copyOf(headerBytes, headerBytes.length)
        );
    }
}
