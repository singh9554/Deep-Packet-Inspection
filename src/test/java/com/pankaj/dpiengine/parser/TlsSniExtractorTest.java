package com.pankaj.dpiengine.parser;

import static org.assertj.core.api.Assertions.assertThat;

import com.pankaj.dpiengine.support.TestPcapFactory;
import org.junit.jupiter.api.Test;

class TlsSniExtractorTest {

    private final TlsSniExtractor extractor = new TlsSniExtractor();

    @Test
    void extractsHostFromClientHello() {
        assertThat(extractor.extract(TestPcapFactory.tlsClientHello("www.youtube.com")))
                .contains("www.youtube.com");
    }
}
