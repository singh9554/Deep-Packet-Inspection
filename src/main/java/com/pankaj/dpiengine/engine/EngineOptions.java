package com.pankaj.dpiengine.engine;

public record EngineOptions(
        EngineMode engineMode,
        int loadBalancers,
        int workersPerLoadBalancer
) {
}
