package com.pankaj.dpiengine.pcap;

public class PcapFormatException extends RuntimeException {

    public PcapFormatException(String message) {
        super(message);
    }

    public PcapFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
