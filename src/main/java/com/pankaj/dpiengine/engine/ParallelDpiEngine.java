package com.pankaj.dpiengine.engine;

import com.pankaj.dpiengine.config.EngineProperties;
import com.pankaj.dpiengine.parser.PacketParser;
import com.pankaj.dpiengine.parser.ParsedPacket;
import com.pankaj.dpiengine.pcap.PcapReader;
import com.pankaj.dpiengine.pcap.PcapWriter;
import com.pankaj.dpiengine.pcap.RawPcapPacket;
import com.pankaj.dpiengine.report.DetectedDomain;
import com.pankaj.dpiengine.report.ThreadStat;
import com.pankaj.dpiengine.rule.RuleSnapshot;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.stereotype.Component;

@Component
public class ParallelDpiEngine implements DpiEngine {

    private final PacketParser packetParser;
    private final PacketProcessor packetProcessor;
    private final EngineProperties engineProperties;

    public ParallelDpiEngine(PacketProcessor packetProcessor, EngineProperties engineProperties) {
        this.packetParser = new PacketParser();
        this.packetProcessor = packetProcessor;
        this.engineProperties = engineProperties;
    }

    @Override
    public EngineMode mode() {
        return EngineMode.MULTI;
    }

    @Override
    public DpiProcessingResult process(Path inputPath, Path outputPath, RuleSnapshot rules, EngineOptions options) {
        Instant startedAt = Instant.now();
        AtomicReference<RuntimeException> failure = new AtomicReference<>();
        AtomicLong totalPackets = new AtomicLong();
        AtomicLong totalBytes = new AtomicLong();
        AtomicLong tcpPackets = new AtomicLong();
        AtomicLong udpPackets = new AtomicLong();
        AtomicLong untrackedPackets = new AtomicLong();

        List<AtomicLong> loadBalancerStats = new ArrayList<>();
        List<Worker> workers = new ArrayList<>();
        List<Thread> workerThreads = new ArrayList<>();
        List<Thread> loadBalancerThreads = new ArrayList<>();

        try (PcapReader reader = new PcapReader(inputPath);
             PcapWriter writer = new PcapWriter(outputPath, reader.globalHeader())) {
            int loadBalancers = Math.max(1, options.loadBalancers());
            int workersPerLoadBalancer = Math.max(1, options.workersPerLoadBalancer());
            int totalWorkers = loadBalancers * workersPerLoadBalancer;

            BlockingQueue<ProcessedEnvelope> writerQueue = new ArrayBlockingQueue<>(engineProperties.getQueueCapacity());
            OrderedWriter orderedWriter = new OrderedWriter(writerQueue, writer, totalWorkers, failure);
            Thread writerThread = new Thread(orderedWriter, "dpi-writer");
            writerThread.start();

            List<BlockingQueue<PacketEnvelope>> loadBalancerQueues = new ArrayList<>();
            for (int lbIndex = 0; lbIndex < loadBalancers; lbIndex++) {
                loadBalancerStats.add(new AtomicLong());
                List<BlockingQueue<PacketEnvelope>> workerQueues = new ArrayList<>();
                for (int workerIndex = 0; workerIndex < workersPerLoadBalancer; workerIndex++) {
                    int globalWorkerIndex = lbIndex * workersPerLoadBalancer + workerIndex;
                    BlockingQueue<PacketEnvelope> workerQueue = new ArrayBlockingQueue<>(engineProperties.getQueueCapacity());
                    workerQueues.add(workerQueue);
                    Worker worker = new Worker(globalWorkerIndex, workerQueue, writerQueue, packetProcessor, rules, failure);
                    workers.add(worker);
                    Thread thread = new Thread(worker, "dpi-fp-" + globalWorkerIndex);
                    workerThreads.add(thread);
                    thread.start();
                }
                BlockingQueue<PacketEnvelope> lbQueue = new ArrayBlockingQueue<>(engineProperties.getQueueCapacity());
                loadBalancerQueues.add(lbQueue);
                LoadBalancer loadBalancer = new LoadBalancer(lbIndex, lbQueue, workerQueues, failure);
                Thread thread = new Thread(loadBalancer, "dpi-lb-" + lbIndex);
                loadBalancerThreads.add(thread);
                thread.start();
            }

            long sequence = 1;
            while (failure.get() == null) {
                RawPcapPacket rawPacket = reader.readNextPacket().orElse(null);
                if (rawPacket == null) {
                    break;
                }
                ParsedPacket parsedPacket = packetParser.parse(rawPacket.data());
                totalPackets.incrementAndGet();
                totalBytes.addAndGet(rawPacket.data().length);
                if (parsedPacket.tcp()) {
                    tcpPackets.incrementAndGet();
                }
                if (parsedPacket.udp()) {
                    udpPackets.incrementAndGet();
                }
                if (!parsedPacket.supportsFlowTracking()) {
                    untrackedPackets.incrementAndGet();
                }

                int lbIndex = routeIndex(parsedPacket, sequence, loadBalancers);
                loadBalancerStats.get(lbIndex).incrementAndGet();
                loadBalancerQueues.get(lbIndex).put(PacketEnvelope.data(sequence, rawPacket, parsedPacket));
                sequence++;
            }

            for (BlockingQueue<PacketEnvelope> queue : loadBalancerQueues) {
                queue.put(PacketEnvelope.poisonPill());
            }
            for (Thread thread : loadBalancerThreads) {
                thread.join();
            }
            for (Thread thread : workerThreads) {
                thread.join();
            }
            writerThread.join();

            if (failure.get() != null) {
                throw failure.get();
            }

            Set<DetectedDomain> detectedDomains = new TreeSet<>((left, right) -> {
                int hostComparison = left.host().compareTo(right.host());
                if (hostComparison != 0) {
                    return hostComparison;
                }
                return left.appType().compareTo(right.appType());
            });
            List<ThreadStat> threadStats = new ArrayList<>();
            for (int index = 0; index < loadBalancerStats.size(); index++) {
                threadStats.add(new ThreadStat("LOAD_BALANCER", "LB" + index, loadBalancerStats.get(index).get()));
            }
            Map<FlowKey, FlowState> aggregatedFlows = new HashMap<>();
            for (Worker worker : workers) {
                threadStats.add(new ThreadStat("FAST_PATH", "FP" + worker.workerId, worker.processedPackets.get()));
                aggregatedFlows.putAll(worker.context.flows());
                detectedDomains.addAll(worker.context.detectedDomains());
            }

            long forwardedPackets = orderedWriter.forwardedPackets.get();
            long droppedPackets = totalPackets.get() - forwardedPackets;
            return new DpiProcessingResult(ReportAssembler.assemble(
                    EngineMode.MULTI,
                    options,
                    totalPackets.get(),
                    totalBytes.get(),
                    tcpPackets.get(),
                    udpPackets.get(),
                    forwardedPackets,
                    droppedPackets,
                    untrackedPackets.get(),
                    startedAt,
                    Instant.now(),
                    aggregatedFlows.values(),
                    detectedDomains,
                    threadStats
            ));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Parallel DPI execution was interrupted", exception);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to close PCAP resources", exception);
        }
    }

    private int routeIndex(ParsedPacket packet, long sequence, int size) {
        if (!packet.supportsFlowTracking()) {
            return Math.floorMod(Long.hashCode(sequence), size);
        }
        return Math.floorMod(FlowKey.fromPacket(packet).hashCode(), size);
    }

        private record PacketEnvelope(long sequence, RawPcapPacket rawPacket, ParsedPacket parsedPacket, boolean poison) {

        static PacketEnvelope data(long sequence, RawPcapPacket rawPacket, ParsedPacket parsedPacket) {
            return new PacketEnvelope(sequence, rawPacket, parsedPacket, false);
        }

        static PacketEnvelope poisonPill() {
            return new PacketEnvelope(-1, null, null, true);
        }
    }

        private record ProcessedEnvelope(long sequence, RawPcapPacket rawPacket, boolean forward, boolean poison) {

        static ProcessedEnvelope data(long sequence, RawPcapPacket rawPacket, boolean forward) {
            return new ProcessedEnvelope(sequence, rawPacket, forward, false);
        }

        static ProcessedEnvelope poisonPill() {
            return new ProcessedEnvelope(-1, null, false, true);
        }
    }

    private final class LoadBalancer implements Runnable {

        private final int loadBalancerId;
        private final BlockingQueue<PacketEnvelope> inputQueue;
        private final List<BlockingQueue<PacketEnvelope>> workerQueues;
        private final AtomicReference<RuntimeException> failure;

        private LoadBalancer(
                int loadBalancerId,
                BlockingQueue<PacketEnvelope> inputQueue,
                List<BlockingQueue<PacketEnvelope>> workerQueues,
                AtomicReference<RuntimeException> failure
        ) {
            this.loadBalancerId = loadBalancerId;
            this.inputQueue = inputQueue;
            this.workerQueues = workerQueues;
            this.failure = failure;
        }

        @Override
        public void run() {
            try {
                while (failure.get() == null) {
                    PacketEnvelope envelope = inputQueue.take();
                    if (envelope.poison()) {
                        break;
                    }
                    int workerIndex = routeIndex(envelope.parsedPacket(), envelope.sequence(), workerQueues.size());
                    workerQueues.get(workerIndex).put(envelope);
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                failure.compareAndSet(null, new IllegalStateException("Load balancer interrupted: " + loadBalancerId, exception));
            } catch (RuntimeException exception) {
                failure.compareAndSet(null, exception);
            } finally {
                for (BlockingQueue<PacketEnvelope> workerQueue : workerQueues) {
                    try {
                        workerQueue.put(PacketEnvelope.poisonPill());
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        failure.compareAndSet(null,
                                new IllegalStateException("Unable to stop fast path workers for LB " + loadBalancerId, exception));
                    }
                }
            }
        }
    }

    private static final class OrderedWriter implements Runnable {

        private final BlockingQueue<ProcessedEnvelope> outputQueue;
        private final PcapWriter writer;
        private final int expectedWorkerPoisons;
        private final AtomicReference<RuntimeException> failure;
        private final AtomicLong forwardedPackets = new AtomicLong();
        private final Map<Long, ProcessedEnvelope> pending = new HashMap<>();
        private long nextSequence = 1;

        private OrderedWriter(
                BlockingQueue<ProcessedEnvelope> outputQueue,
                PcapWriter writer,
                int expectedWorkerPoisons,
                AtomicReference<RuntimeException> failure
        ) {
            this.outputQueue = outputQueue;
            this.writer = writer;
            this.expectedWorkerPoisons = expectedWorkerPoisons;
            this.failure = failure;
        }

        @Override
        public void run() {
            int poisonCount = 0;
            try {
                while (poisonCount < expectedWorkerPoisons || !pending.isEmpty()) {
                    ProcessedEnvelope envelope = outputQueue.take();
                    if (envelope.poison()) {
                        poisonCount++;
                        continue;
                    }
                    pending.put(envelope.sequence(), envelope);
                    flushPending();
                }
                flushPending();
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                failure.compareAndSet(null, new IllegalStateException("Ordered writer interrupted", exception));
            } catch (RuntimeException exception) {
                failure.compareAndSet(null, exception);
            }
        }

        private void flushPending() {
            while (true) {
                ProcessedEnvelope envelope = pending.remove(nextSequence);
                if (envelope == null) {
                    return;
                }
                    if (envelope.forward()) {
                        writer.writePacket(envelope.rawPacket());
                        forwardedPackets.incrementAndGet();
                }
                nextSequence++;
            }
        }
    }

    private static final class Worker implements Runnable {

        private final int workerId;
        private final BlockingQueue<PacketEnvelope> inputQueue;
        private final BlockingQueue<ProcessedEnvelope> outputQueue;
        private final PacketProcessor packetProcessor;
        private final RuleSnapshot rules;
        private final AtomicReference<RuntimeException> failure;
        private final FlowTableContext context = new FlowTableContext(new HashMap<>());
        private final AtomicLong processedPackets = new AtomicLong();

        private Worker(
                int workerId,
                BlockingQueue<PacketEnvelope> inputQueue,
                BlockingQueue<ProcessedEnvelope> outputQueue,
                PacketProcessor packetProcessor,
                RuleSnapshot rules,
                AtomicReference<RuntimeException> failure
        ) {
            this.workerId = workerId;
            this.inputQueue = inputQueue;
            this.outputQueue = outputQueue;
            this.packetProcessor = packetProcessor;
            this.rules = rules;
            this.failure = failure;
        }

        @Override
        public void run() {
            try {
                while (failure.get() == null) {
                    PacketEnvelope envelope = inputQueue.take();
                    if (envelope.poison()) {
                        break;
                    }
                    processedPackets.incrementAndGet();
                    PacketDecision decision = packetProcessor.process(
                            envelope.rawPacket(),
                            envelope.parsedPacket(),
                            context,
                            rules
                    );
                    outputQueue.put(ProcessedEnvelope.data(envelope.sequence(), envelope.rawPacket(), decision.forward()));
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                failure.compareAndSet(null, new IllegalStateException("Fast path worker interrupted: " + workerId, exception));
            } catch (RuntimeException exception) {
                failure.compareAndSet(null, exception);
            } finally {
                try {
                    outputQueue.put(ProcessedEnvelope.poisonPill());
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    failure.compareAndSet(null,
                            new IllegalStateException("Unable to signal writer shutdown from worker " + workerId, exception));
                }
            }
        }
    }
}
