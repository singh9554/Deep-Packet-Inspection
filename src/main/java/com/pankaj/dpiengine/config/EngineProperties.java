package com.pankaj.dpiengine.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "dpi.engine")
public class EngineProperties {

    private int clientPayloadCap = 16_384;
    private int queueCapacity = 1_024;
    private int defaultLoadBalancers = 2;
    private int defaultWorkersPerLoadBalancer = 2;

    public int getClientPayloadCap() {
        return clientPayloadCap;
    }

    public void setClientPayloadCap(int clientPayloadCap) {
        this.clientPayloadCap = clientPayloadCap;
    }

    public int getQueueCapacity() {
        return queueCapacity;
    }

    public void setQueueCapacity(int queueCapacity) {
        this.queueCapacity = queueCapacity;
    }

    public int getDefaultLoadBalancers() {
        return defaultLoadBalancers;
    }

    public void setDefaultLoadBalancers(int defaultLoadBalancers) {
        this.defaultLoadBalancers = defaultLoadBalancers;
    }

    public int getDefaultWorkersPerLoadBalancer() {
        return defaultWorkersPerLoadBalancer;
    }

    public void setDefaultWorkersPerLoadBalancer(int defaultWorkersPerLoadBalancer) {
        this.defaultWorkersPerLoadBalancer = defaultWorkersPerLoadBalancer;
    }
}
