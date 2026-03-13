package com.pankaj.dpiengine.pcap;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

public class PcapReader implements AutoCloseable {

    private final InputStream inputStream;
    private final PcapGlobalHeader globalHeader;

    public PcapReader(Path path) {
        try {
            this.inputStream = Files.newInputStream(path);
            byte[] headerBytes = inputStream.readNBytes(24);
            this.globalHeader = PcapGlobalHeader.parse(headerBytes);
            if (globalHeader.network() != 1) {
                throw new PcapFormatException("Only Ethernet link type PCAP files are supported");
            }
        } catch (IOException exception) {
            throw new PcapFormatException("Unable to read PCAP file: " + path, exception);
        }
    }

    public PcapGlobalHeader globalHeader() {
        return globalHeader;
    }

    public Optional<RawPcapPacket> readNextPacket() {
        try {
            byte[] packetHeaderBytes = inputStream.readNBytes(16);
            if (packetHeaderBytes.length == 0) {
                return Optional.empty();
            }
            if (packetHeaderBytes.length < 16) {
                throw new PcapFormatException("Unexpected end of file while reading packet header");
            }
            PcapPacketHeader packetHeader = PcapPacketHeader.parse(packetHeaderBytes, globalHeader.byteOrder());
            if (packetHeader.includedLength() > Integer.MAX_VALUE) {
                throw new PcapFormatException("Packet length exceeds supported in-memory size");
            }
            byte[] packetData = inputStream.readNBytes((int) packetHeader.includedLength());
            if (packetData.length < packetHeader.includedLength()) {
                throw new PcapFormatException("Unexpected end of file while reading packet payload");
            }
            return Optional.of(new RawPcapPacket(packetHeader, packetData));
        } catch (IOException exception) {
            throw new PcapFormatException("Unable to read packet from PCAP", exception);
        }
    }

    @Override
    public void close() throws IOException {
        inputStream.close();
    }
}
