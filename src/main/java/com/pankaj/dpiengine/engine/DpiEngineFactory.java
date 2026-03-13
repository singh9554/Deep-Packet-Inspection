package com.pankaj.dpiengine.engine;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class DpiEngineFactory {

    private final Map<EngineMode, DpiEngine> engines;

    public DpiEngineFactory(java.util.List<DpiEngine> engines) {
        this.engines = engines.stream().collect(Collectors.toMap(DpiEngine::mode, Function.identity()));
    }

    public DpiEngine get(EngineMode mode) {
        DpiEngine engine = engines.get(mode);
        if (engine == null) {
            throw new IllegalArgumentException("Unsupported engine mode: " + mode);
        }
        return engine;
    }
}
