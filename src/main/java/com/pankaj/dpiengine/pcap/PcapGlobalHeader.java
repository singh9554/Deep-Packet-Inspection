package com.pankaj.dpiengine.pcap;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

public record PcapGlobalHeader(
        ByteOrder byteOrder,
        boolean nanosecondResolution,
        int versionMajor,
        int versionMinor,
        long snapLen,
        long network,
        byte[] rawBytes
) {

    private static final byte[] MAGIC_PCAP_LE = {(byte) 0xd4, (byte) 0xc3, (byte) 0xb2, (byte) 0xa1};
    private static final byte[] MAGIC_PCAP_BE = {(byte) 0xa1, (byte) 0xb2, (byte) 0xc3, (byte) 0xd4};
    private static final byte[] MAGIC_PCAP_LE_NANO = {(byte) 0x4d, (byte) 0x3c, (byte) 0xb2, (byte) 0xa1};
    private static final byte[] MAGIC_PCAP_BE_NANO = {(byte) 0xa1, (byte) 0xb2, (byte) 0x3c, (byte) 0x4d};
    private static final byte[] MAGIC_PCAP_NG = {(byte) 0x0a, (byte) 0x0d, (byte) 0x0d, (byte) 0x0a};

    public static PcapGlobalHeader parse(byte[] headerBytes) {
        if (headerBytes.length < 24) {
            throw new PcapFormatException("PCAP global header is incomplete");
        }
        ByteOrder byteOrder;
        boolean nanosecondResolution;
        byte[] magic = Arrays.copyOfRange(headerBytes, 0, 4);
        if (Arrays.equals(magic, MAGIC_PCAP_NG)) {
            throw new PcapFormatException("PCAP-NG is not supported in v1");
        }
        if (Arrays.equals(magic, MAGIC_PCAP_LE)) {
            byteOrder = ByteOrder.LITTLE_ENDIAN;
            nanosecondResolution = false;
        } else if (Arrays.equals(magic, MAGIC_PCAP_BE)) {
            byteOrder = ByteOrder.BIG_ENDIAN;
            nanosecondResolution = false;
        } else if (Arrays.equals(magic, MAGIC_PCAP_LE_NANO)) {
            byteOrder = ByteOrder.LITTLE_ENDIAN;
            nanosecondResolution = true;
        } else if (Arrays.equals(magic, MAGIC_PCAP_BE_NANO)) {
            byteOrder = ByteOrder.BIG_ENDIAN;
            nanosecondResolution = true;
        } else {
            throw new PcapFormatException("Unsupported PCAP magic number");
        }

        ByteBuffer buffer = ByteBuffer.wrap(headerBytes).order(byteOrder);
        buffer.position(4);
        int versionMajor = Short.toUnsignedInt(buffer.getShort());
        int versionMinor = Short.toUnsignedInt(buffer.getShort());
        buffer.getInt();
        buffer.getInt();
        long snapLen = Integer.toUnsignedLong(buffer.getInt());
        long network = Integer.toUnsignedLong(buffer.getInt());
        return new PcapGlobalHeader(
                byteOrder,
                nanosecondResolution,
                versionMajor,
                versionMinor,
                snapLen,
                network,
                Arrays.copyOf(headerBytes, headerBytes.length)
        );
    }
}
