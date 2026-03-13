package com.pankaj.dpiengine.parser;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

public class TlsSniExtractor {

    public Optional<String> extract(byte[] payload) {
        if (payload.length < 9) {
            return Optional.empty();
        }
        if (Byte.toUnsignedInt(payload[0]) != 0x16) {
            return Optional.empty();
        }
        int recordLength = readUInt16(payload, 3);
        if (payload.length < 5 + recordLength) {
            return Optional.empty();
        }
        if (Byte.toUnsignedInt(payload[5]) != 0x01) {
            return Optional.empty();
        }

        int offset = 9;
        if (payload.length < offset + 34) {
            return Optional.empty();
        }
        offset += 2 + 32;

        if (offset >= payload.length) {
            return Optional.empty();
        }
        int sessionIdLength = Byte.toUnsignedInt(payload[offset]);
        offset += 1 + sessionIdLength;

        if (offset + 2 > payload.length) {
            return Optional.empty();
        }
        int cipherSuiteLength = readUInt16(payload, offset);
        offset += 2 + cipherSuiteLength;

        if (offset >= payload.length) {
            return Optional.empty();
        }
        int compressionMethodsLength = Byte.toUnsignedInt(payload[offset]);
        offset += 1 + compressionMethodsLength;

        if (offset + 2 > payload.length) {
            return Optional.empty();
        }
        int extensionsLength = readUInt16(payload, offset);
        offset += 2;
        int extensionsEnd = Math.min(payload.length, offset + extensionsLength);

        while (offset + 4 <= extensionsEnd) {
            int extensionType = readUInt16(payload, offset);
            int extensionLength = readUInt16(payload, offset + 2);
            offset += 4;
            if (offset + extensionLength > extensionsEnd) {
                return Optional.empty();
            }
            if (extensionType == 0x0000) {
                return parseServerName(payload, offset, extensionLength);
            }
            offset += extensionLength;
        }
        return Optional.empty();
    }

    private Optional<String> parseServerName(byte[] payload, int offset, int extensionLength) {
        if (extensionLength < 5 || offset + extensionLength > payload.length) {
            return Optional.empty();
        }
        int listLength = readUInt16(payload, offset);
        int cursor = offset + 2;
        int listEnd = Math.min(offset + 2 + listLength, offset + extensionLength);
        while (cursor + 3 <= listEnd) {
            int nameType = Byte.toUnsignedInt(payload[cursor]);
            int nameLength = readUInt16(payload, cursor + 1);
            cursor += 3;
            if (cursor + nameLength > listEnd) {
                return Optional.empty();
            }
            if (nameType == 0) {
                return Optional.of(new String(payload, cursor, nameLength, StandardCharsets.US_ASCII)
                        .toLowerCase(Locale.ROOT));
            }
            cursor += nameLength;
        }
        return Optional.empty();
    }

    private int readUInt16(byte[] data, int offset) {
        return (Byte.toUnsignedInt(data[offset]) << 8) | Byte.toUnsignedInt(data[offset + 1]);
    }
}
