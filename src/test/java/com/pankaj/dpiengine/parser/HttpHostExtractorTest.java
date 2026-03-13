package com.pankaj.dpiengine.parser;

import static org.assertj.core.api.Assertions.assertThat;

import com.pankaj.dpiengine.support.TestPcapFactory;
import org.junit.jupiter.api.Test;

class HttpHostExtractorTest {

    private final HttpHostExtractor extractor = new HttpHostExtractor();

    @Test
    void extractsHostHeaderFromHttpRequest() {
        assertThat(extractor.extract(TestPcapFactory.httpGet("github.com")))
                .contains("github.com");
    }
}
