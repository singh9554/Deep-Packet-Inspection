package com.pankaj.dpiengine.engine;

import com.pankaj.dpiengine.rule.RuleSnapshot;
import java.nio.file.Path;

public interface DpiEngine {

    EngineMode mode();

    DpiProcessingResult process(Path inputPath, Path outputPath, RuleSnapshot rules, EngineOptions options);
}
