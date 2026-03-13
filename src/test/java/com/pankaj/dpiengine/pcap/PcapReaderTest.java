package com.pankaj.dpiengine.pcap;

import static org.assertj.core.api.Assertions.assertThat;

import com.pankaj.dpiengine.support.TestPcapFactory;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PcapReaderTest {

    @TempDir
    Path tempDir;

    @Test
    void readsClassicPcapPackets() throws Exception {
        Path pcap = TestPcapFactory.writePcap(
                tempDir.resolve("sample.pcap"),
                List.of(TestPcapFactory.udpPacket("10.0.0.1", 53000, "8.8.8.8", 53, new byte[]{1, 2, 3, 4}))
        );

        try (PcapReader reader = new PcapReader(pcap)) {
            assertThat(reader.globalHeader().network()).isEqualTo(1);
            assertThat(reader.readNextPacket()).isPresent();
            assertThat(reader.readNextPacket()).isEmpty();
        }
    }
}
