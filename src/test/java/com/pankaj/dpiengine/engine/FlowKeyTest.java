package com.pankaj.dpiengine.engine;

import static org.assertj.core.api.Assertions.assertThat;

import com.pankaj.dpiengine.parser.PacketParser;
import com.pankaj.dpiengine.parser.ParsedPacket;
import com.pankaj.dpiengine.support.TestPcapFactory;
import org.junit.jupiter.api.Test;

class FlowKeyTest {

    private final PacketParser parser = new PacketParser();

    @Test
    void producesSameKeyForBothDirections() {
        ParsedPacket outbound = parser.parse(TestPcapFactory.tcpPacket(
                "10.0.0.1", 50000, "142.250.1.1", 443, new byte[]{1}
        ));
        ParsedPacket inbound = parser.parse(TestPcapFactory.tcpPacket(
                "142.250.1.1", 443, "10.0.0.1", 50000, new byte[]{2}
        ));

        assertThat(FlowKey.fromPacket(outbound)).isEqualTo(FlowKey.fromPacket(inbound));
    }
}
