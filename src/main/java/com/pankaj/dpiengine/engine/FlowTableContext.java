package com.pankaj.dpiengine.engine;

import com.pankaj.dpiengine.report.DetectedDomain;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

class FlowTableContext {

    private final Map<FlowKey, FlowState> flows;
    private final Set<DetectedDomain> detectedDomains = new LinkedHashSet<>();

    FlowTableContext(Map<FlowKey, FlowState> flows) {
        this.flows = flows;
    }

    public Map<FlowKey, FlowState> flows() {
        return flows;
    }

    public Collection<FlowState> flowStates() {
        return flows.values();
    }

    public Set<DetectedDomain> detectedDomains() {
        return detectedDomains;
    }
}
