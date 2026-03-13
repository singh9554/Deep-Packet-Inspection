package com.pankaj.dpiengine.pcap;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public class PcapWriter implements AutoCloseable {

    private final OutputStream outputStream;

    public PcapWriter(Path path, PcapGlobalHeader globalHeader) {
        try {
            Files.createDirectories(path.getParent());
            this.outputStream = Files.newOutputStream(path);
            this.outputStream.write(globalHeader.rawBytes());
        } catch (IOException exception) {
            throw new PcapFormatException("Unable to open output PCAP: " + path, exception);
        }
    }

    public synchronized void writePacket(RawPcapPacket packet) {
        try {
            outputStream.write(packet.header().rawBytes());
            outputStream.write(packet.data());
        } catch (IOException exception) {
            throw new PcapFormatException("Unable to write output PCAP packet", exception);
        }
    }

    @Override
    public void close() throws IOException {
        outputStream.close();
    }
}
