package com.pankaj.dpiengine.support;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class TestPcapFactory {

    private TestPcapFactory() {
    }

    public static Path writePcap(Path path, List<byte[]> packets) throws IOException {
        Files.write(path, pcapBytes(packets));
        return path;
    }

    public static byte[] pcapBytes(List<byte[]> packets) {
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            output.write(globalHeader());
            int timestamp = 1;
            for (byte[] packet : packets) {
                output.write(packetHeader(timestamp++, packet.length));
                output.write(packet);
            }
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to generate test PCAP", exception);
        }
    }

    public static byte[] tcpPacket(String srcIp, int srcPort, String dstIp, int dstPort, byte[] payload) {
        return ethernetIpv4Packet(srcIp, dstIp, (byte) 6, tcpSegment(srcPort, dstPort, payload));
    }

    public static byte[] udpPacket(String srcIp, int srcPort, String dstIp, int dstPort, byte[] payload) {
        return ethernetIpv4Packet(srcIp, dstIp, (byte) 17, udpSegment(srcPort, dstPort, payload));
    }

    public static byte[] httpGet(String host) {
        return ("GET / HTTP/1.1\r\nHost: " + host + "\r\nUser-Agent: test\r\n\r\n")
                .getBytes(StandardCharsets.US_ASCII);
    }

    public static byte[] tlsClientHello(String host) {
        byte[] serverName = host.getBytes(StandardCharsets.US_ASCII);
        ByteArrayOutputStream sniData = new ByteArrayOutputStream();
        sniData.write(0x00);
        sniData.write(0x00);
        writeUInt16(sniData, serverName.length + 5);
        writeUInt16(sniData, serverName.length + 3);
        sniData.write(0x00);
        writeUInt16(sniData, serverName.length);
        sniData.writeBytes(serverName);

        ByteArrayOutputStream clientHello = new ByteArrayOutputStream();
        clientHello.write(0x03);
        clientHello.write(0x03);
        clientHello.writeBytes(new byte[32]);
        clientHello.write(0x00);
        writeUInt16(clientHello, 2);
        clientHello.write(0x13);
        clientHello.write(0x01);
        clientHello.write(0x01);
        clientHello.write(0x00);
        writeUInt16(clientHello, sniData.size());
        clientHello.writeBytes(sniData.toByteArray());

        byte[] helloBody = clientHello.toByteArray();
        ByteArrayOutputStream handshake = new ByteArrayOutputStream();
        handshake.write(0x01);
        writeUInt24(handshake, helloBody.length);
        handshake.writeBytes(helloBody);

        byte[] handshakeBytes = handshake.toByteArray();
        ByteArrayOutputStream record = new ByteArrayOutputStream();
        record.write(0x16);
        record.write(0x03);
        record.write(0x01);
        writeUInt16(record, handshakeBytes.length);
        record.writeBytes(handshakeBytes);
        return record.toByteArray();
    }

    private static byte[] globalHeader() {
        ByteBuffer buffer = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN);
        buffer.putInt(0xa1b2c3d4);
        buffer.putShort((short) 2);
        buffer.putShort((short) 4);
        buffer.putInt(0);
        buffer.putInt(0);
        buffer.putInt(65535);
        buffer.putInt(1);
        return buffer.array();
    }

    private static byte[] packetHeader(int timestamp, int length) {
        ByteBuffer buffer = ByteBuffer.allocate(16).order(ByteOrder.LITTLE_ENDIAN);
        buffer.putInt(timestamp);
        buffer.putInt(0);
        buffer.putInt(length);
        buffer.putInt(length);
        return buffer.array();
    }

    private static byte[] ethernetIpv4Packet(String srcIp, String dstIp, byte protocol, byte[] transportSegment) {
        ByteBuffer buffer = ByteBuffer.allocate(14 + 20 + transportSegment.length);
        buffer.put(new byte[]{0, 1, 2, 3, 4, 5});
        buffer.put(new byte[]{6, 7, 8, 9, 10, 11});
        buffer.putShort((short) 0x0800);
        buffer.put((byte) 0x45);
        buffer.put((byte) 0x00);
        buffer.putShort((short) (20 + transportSegment.length));
        buffer.putShort((short) 0);
        buffer.putShort((short) 0x4000);
        buffer.put((byte) 64);
        buffer.put(protocol);
        buffer.putShort((short) 0);
        buffer.put(ipv4Bytes(srcIp));
        buffer.put(ipv4Bytes(dstIp));
        buffer.put(transportSegment);
        return buffer.array();
    }

    private static byte[] tcpSegment(int srcPort, int dstPort, byte[] payload) {
        ByteBuffer buffer = ByteBuffer.allocate(20 + payload.length);
        buffer.putShort((short) srcPort);
        buffer.putShort((short) dstPort);
        buffer.putInt(1);
        buffer.putInt(0);
        buffer.put((byte) 0x50);
        buffer.put((byte) 0x18);
        buffer.putShort((short) 65535);
        buffer.putShort((short) 0);
        buffer.putShort((short) 0);
        buffer.put(payload);
        return buffer.array();
    }

    private static byte[] udpSegment(int srcPort, int dstPort, byte[] payload) {
        ByteBuffer buffer = ByteBuffer.allocate(8 + payload.length);
        buffer.putShort((short) srcPort);
        buffer.putShort((short) dstPort);
        buffer.putShort((short) (8 + payload.length));
        buffer.putShort((short) 0);
        buffer.put(payload);
        return buffer.array();
    }

    private static byte[] ipv4Bytes(String address) {
        try {
            return InetAddress.getByName(address).getAddress();
        } catch (IOException exception) {
            throw new IllegalArgumentException("Invalid IPv4 test address: " + address, exception);
        }
    }

    private static void writeUInt16(ByteArrayOutputStream output, int value) {
        output.write((value >>> 8) & 0xff);
        output.write(value & 0xff);
    }

    private static void writeUInt24(ByteArrayOutputStream output, int value) {
        output.write((value >>> 16) & 0xff);
        output.write((value >>> 8) & 0xff);
        output.write(value & 0xff);
    }
}
