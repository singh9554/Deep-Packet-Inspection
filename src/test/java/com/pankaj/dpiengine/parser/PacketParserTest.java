package com.pankaj.dpiengine.parser;

import static org.assertj.core.api.Assertions.assertThat;

import com.pankaj.dpiengine.support.TestPcapFactory;
import org.junit.jupiter.api.Test;

class PacketParserTest {

    private final PacketParser parser = new PacketParser();

    @Test
    void parsesTcpPacketFields() {
        byte[] packet = TestPcapFactory.tcpPacket("10.0.0.1", 50000, "142.250.1.1", 443, new byte[]{1, 2, 3});
        ParsedPacket parsed = parser.parse(packet);

        assertThat(parsed.ipv4()).isTrue();
        assertThat(parsed.tcp()).isTrue();
        assertThat(parsed.sourcePort()).isEqualTo(50000);
        assertThat(parsed.destinationPort()).isEqualTo(443);
        assertThat(PacketParser.formatIpv4(parsed.sourceIp())).isEqualTo("10.0.0.1");
        assertThat(parsed.payloadLength()).isEqualTo(3);
    }
}
