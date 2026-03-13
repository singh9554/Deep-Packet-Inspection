package com.pankaj.dpiengine.engine;

public record PacketDecision(boolean forward) {

    public static PacketDecision allow() {
        return new PacketDecision(true);
    }

    public static PacketDecision block() {
        return new PacketDecision(false);
    }
}
