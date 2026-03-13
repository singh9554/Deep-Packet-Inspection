# DPI Engine - Deep Packet Inspection System

`dpi-engine` is a Java 25 + Spring Boot 4 service that performs offline deep packet inspection on classic Ethernet PCAP files.

It accepts an uploaded `.pcap`, parses packets, tracks flows, extracts TLS SNI or HTTP `Host`, applies blocking rules, writes a filtered output PCAP, and exposes a structured processing report over REST.

## Table of Contents

1. What is DPI?
2. Networking Background
3. Project Overview
4. What This Java Version Supports
5. High-Level Architecture
6. Package Structure
7. The Journey of a Packet
8. How Flow Tracking Works
9. How SNI and HTTP Host Extraction Work
10. How Blocking Works
11. REST API
12. Build and Run
13. Example Usage
14. Understanding the Report
15. Testing
16. Limitations and Next Steps

## 1. What is DPI?

Deep Packet Inspection (DPI) means inspecting traffic beyond just source and destination addresses.

Basic firewalls usually care about headers:

- Source IP
- Destination IP
- Source port
- Destination port
- Protocol

DPI goes further and inspects packet payloads when possible.

This project focuses on a realistic offline use case:

```text
input.pcap -> DPI Engine -> filtered output.pcap
                       -> processing report
```

The engine can:

- Parse Ethernet + IPv4 + TCP/UDP packets
- Detect generic traffic types like HTTP, HTTPS, and DNS
- Extract TLS SNI from HTTPS ClientHello packets
- Extract HTTP `Host` headers from cleartext HTTP requests
- Classify some well-known applications like YouTube, Facebook, Google, GitHub, and TikTok
- Block traffic by source IP, app type, or detected domain

## 2. Networking Background

### Network layers

```text
Layer 7  Application  HTTP, TLS, DNS
Layer 4  Transport    TCP, UDP
Layer 3  Network      IPv4
Layer 2  Data Link    Ethernet
```

### Packet structure

```text
Ethernet Header
  -> IPv4 Header
     -> TCP/UDP Header
        -> Payload
```

### The five-tuple

A flow is identified by:

- Source IP
- Destination IP
- Source port
- Destination port
- Protocol

This project stores flows in a direction-agnostic form so both directions of the same connection map to one shared flow state.

### Why TLS SNI matters

For HTTPS, the payload becomes encrypted after the TLS handshake. But the early `ClientHello` message still includes the destination hostname in the Server Name Indication (SNI) extension.

That lets the engine identify domains like:

- `www.youtube.com`
- `github.com`
- `www.google.com`

without decrypting the rest of the traffic.

## 3. Project Overview

This implementation is a backend service rather than a command-line-only tool.

Main workflow:

1. Upload a `.pcap` file
2. Choose `SINGLE` or `MULTI` engine mode
3. The service creates an async job
4. The engine processes packets and applies rules
5. The service stores:
   - `input.pcap`
   - `output.pcap`
   - `report.json`
6. You poll the job status, then download the report and filtered output

## 4. What This Java Version Supports

### Supported in v1

- Classic PCAP files
- Ethernet link type
- IPv4
- TCP and UDP
- TLS SNI extraction
- HTTP `Host` extraction
- In-memory rule management
- Async job processing
- Single-thread and multi-thread engines
- OpenAPI and Swagger UI

### Explicitly out of scope in v1

- PCAP-NG
- IPv6
- Live capture from network interfaces
- QUIC / HTTP3
- TLS decryption
- Database persistence
- Authentication and authorization

## 5. High-Level Architecture

### Service architecture

```text
Client
  -> REST API
     -> Job Service
        -> Rule snapshot
        -> DPI Engine (single or multi)
           -> output.pcap
           -> report.json
```

### Single-thread engine

```text
PcapReader -> PacketParser -> Flow Tracker -> Inspect -> Rules -> PcapWriter
```

### Multi-thread engine

```text
Reader
  -> Load Balancer queues
     -> Fast Path workers
        -> Ordered Writer
```

The parallel engine preserves input packet order in the output file by assigning every packet a sequence number and resequencing before writing.

## 6. Package Structure

```text
src/main/java/com/pankaj/dpiengine
├── api       # REST controllers, DTOs, exception handling
├── config    # async executor, Jackson, OpenAPI, properties
├── engine    # single/multi engine, flow state, classifiers, report assembly
├── job       # async job lifecycle and in-memory job store
├── parser    # Ethernet/IPv4/TCP/UDP parsing, SNI and Host extractors
├── pcap      # PCAP reader/writer and format validation
├── report    # report models
├── rule      # rule model, snapshots, in-memory rule service
└── storage   # per-job file storage and startup cleanup
```

Tests live under `src/test/java/com/pankaj/dpiengine`.

## 7. The Journey of a Packet

### Step 1: Read the PCAP

`PcapReader` opens the file, validates the global header, rejects PCAP-NG, and ensures the link type is Ethernet.

### Step 2: Parse the packet

`PacketParser` extracts:

- EtherType
- IPv4 addresses
- TCP or UDP ports
- Transport protocol
- Payload offset and payload length

If the packet is IPv6, the job fails with a clear v1 limitation message.

### Step 3: Build or find the flow

If the packet is IPv4 TCP/UDP, the engine builds a direction-agnostic `FlowKey`.

The first packet seen for a flow also establishes:

- Flow initiator IP
- Flow initiator port
- Flow responder IP
- Flow responder port

The initiator is important because source-IP blocking rules apply to that first-seen endpoint.

### Step 4: Determine the base app

The engine sets an initial app type from ports:

- Port `53` UDP -> `DNS`
- Port `80` -> `HTTP`
- Port `443` -> `HTTPS`
- Otherwise -> `UNKNOWN`

### Step 5: Buffer early client payload

For client-to-server TCP packets, the engine buffers up to `16 KB` of early payload per flow.

That buffer is used for:

- TLS ClientHello SNI parsing
- HTTP `Host` header parsing

### Step 6: Extract host information

If the buffered payload contains:

- a TLS ClientHello with SNI, or
- an HTTP request with a `Host` header,

the engine normalizes the host and maps it to a more specific app type.

Examples:

- `www.youtube.com` -> `YOUTUBE`
- `github.com` -> `GITHUB`
- `www.google.com` -> `GOOGLE`

### Step 7: Apply rules

Rules are checked in this order:

1. Source IP
2. App type
3. Domain substring match

If the current packet is the one that first proves the flow should be blocked, that packet is dropped, the flow is marked blocked, and all later packets in the same flow are also dropped.

### Step 8: Write or drop

- Forwarded packets are written to `output.pcap`
- Dropped packets are excluded from the output

### Step 9: Build the report

At the end of the run the engine returns totals such as:

- packet counts
- protocol counts
- forwarded vs dropped
- blocked flows
- application breakdown
- detected domains
- thread stats for multi-thread mode

## 8. How Flow Tracking Works

Each flow stores:

- initiator and responder endpoints
- current app classification
- detected host
- blocked flag
- buffered early client payload
- packet count

The packet count is stored at the flow level so final application breakdown is based on the final classified flow state rather than only the packet where classification first happened.

## 9. How SNI and HTTP Host Extraction Work

### TLS SNI extraction

The TLS inspector looks for:

- record type `0x16` for handshake
- handshake type `0x01` for ClientHello
- extension type `0x0000` for SNI

If found, it extracts the hostname and converts it to lowercase.

### HTTP Host extraction

The HTTP inspector:

- checks that the payload starts with a request method
- scans headers
- extracts the `Host:` value

## 10. How Blocking Works

### Rule types

| Rule type | Example | Meaning |
| --- | --- | --- |
| `IP` | `10.0.0.1` | Block flows whose initiator IP matches exactly |
| `APP` | `YOUTUBE` | Block classified application traffic |
| `DOMAIN` | `facebook` | Block any detected host containing the substring |

### Important behavior

- IP rules can block immediately on the first packet of a flow
- App and domain rules often become meaningful only after inspection
- Packets before classification are allowed unless another rule already blocks them
- Once a flow is blocked, all later packets in that flow are dropped

## 11. REST API

### Jobs

`POST /api/v1/jobs`

Multipart upload endpoint.

Parameters:

- `file`: required `.pcap`
- `engineMode`: `SINGLE` or `MULTI`
- `loadBalancers`: optional, used for `MULTI`
- `workersPerLoadBalancer`: optional, used for `MULTI`

`GET /api/v1/jobs/{jobId}`

Returns:

- job status
- selected engine mode
- thread counts
- timestamps
- final counters when available

`GET /api/v1/jobs/{jobId}/report`

Returns the JSON report after completion.

`GET /api/v1/jobs/{jobId}/output`

Downloads the filtered output PCAP after completion.

### Rules

`GET /api/v1/rules`

List rules.

`POST /api/v1/rules`

Create a rule.

Example:

```json
{
  "type": "APP",
  "value": "YOUTUBE",
  "description": "Block YouTube traffic"
}
```

`PATCH /api/v1/rules/{ruleId}`

Update `value`, `enabled`, or `description`.

`DELETE /api/v1/rules/{ruleId}`

Delete a rule.

### Health and docs

- `GET /actuator/health`
- `GET /v3/api-docs`
- `GET /swagger-ui.html`

## 12. Build and Run

### Requirements

- Java 25
- Network access for Maven dependency download on the first build

### Build

```bash
./mvnw test
```

### Run

```bash
./mvnw spring-boot:run
```

By default the service starts on `http://localhost:8080`.

## 13. Example Usage

### 1. Start the service

```bash
./mvnw spring-boot:run
```

### 2. Add rules

```bash
curl -X POST http://localhost:8080/api/v1/rules \
  -H "Content-Type: application/json" \
  -d '{"type":"APP","value":"YOUTUBE","description":"Block YouTube"}'
```

```bash
curl -X POST http://localhost:8080/api/v1/rules \
  -H "Content-Type: application/json" \
  -d '{"type":"DOMAIN","value":"facebook","description":"Block Facebook hosts"}'
```

### 3. Submit a job

```bash
curl -X POST http://localhost:8080/api/v1/jobs \
  -F "file=@capture.pcap" \
  -F "engineMode=MULTI" \
  -F "loadBalancers=2" \
  -F "workersPerLoadBalancer=2"
```

Example response:

```json
{
  "jobId": "8d06d1f5-51a7-4808-a9d3-76d8a4d3f45b",
  "status": "QUEUED",
  "statusUrl": "/api/v1/jobs/8d06d1f5-51a7-4808-a9d3-76d8a4d3f45b",
  "reportUrl": "/api/v1/jobs/8d06d1f5-51a7-4808-a9d3-76d8a4d3f45b/report",
  "outputUrl": "/api/v1/jobs/8d06d1f5-51a7-4808-a9d3-76d8a4d3f45b/output"
}
```

### 4. Poll for status

```bash
curl http://localhost:8080/api/v1/jobs/8d06d1f5-51a7-4808-a9d3-76d8a4d3f45b
```

### 5. Fetch report

```bash
curl http://localhost:8080/api/v1/jobs/8d06d1f5-51a7-4808-a9d3-76d8a4d3f45b/report
```

### 6. Download filtered PCAP

```bash
curl -L http://localhost:8080/api/v1/jobs/8d06d1f5-51a7-4808-a9d3-76d8a4d3f45b/output -o output.pcap
```

## 14. Understanding the Report

Example report fields:

- `engineMode`
- `loadBalancers`
- `workersPerLoadBalancer`
- `totalPackets`
- `totalBytes`
- `tcpPackets`
- `udpPackets`
- `forwardedPackets`
- `droppedPackets`
- `blockedFlows`
- `applicationBreakdown`
- `detectedDomains`
- `threadStats`

Example `applicationBreakdown`:

```json
{
  "YouTube": 2,
  "GitHub": 1,
  "DNS": 1
}
```

Example `threadStats` in multi-thread mode:

```json
[
  {"stage":"LOAD_BALANCER","name":"LB0","packets":24},
  {"stage":"LOAD_BALANCER","name":"LB1","packets":18},
  {"stage":"FAST_PATH","name":"FP0","packets":12},
  {"stage":"FAST_PATH","name":"FP1","packets":10}
]
```

## 15. Testing

The test suite covers:

- PCAP parsing
- TCP/IP parsing
- TLS SNI extraction
- HTTP Host extraction
- flow-key normalization
- rule snapshot behavior
- storage cleanup
- single vs multi-engine consistency
- async job API integration

Run the full suite with:

```bash
./mvnw test
```

## 16. Limitations and Next Steps

### Current limitations

- No persistent database for jobs or rules
- No live packet capture
- No packet reassembly beyond simple early client-payload buffering
- No TLS decryption
- No QUIC support
- No authentication

### Good next improvements

- Add PostgreSQL persistence for jobs and rules
- Add live capture support with a capture adapter
- Add IPv6 parsing
- Add QUIC and HTTP/3 classification
- Add more application signatures
- Add a dashboard for live job status and report visualization
- Add packet reassembly using TCP sequence tracking

## Summary

This project demonstrates:

- network protocol parsing in Java
- offline deep packet inspection
- flow-based state tracking
- SNI and HTTP host extraction
- rule-based traffic blocking
- parallel packet processing with ordered output
- Spring Boot async job orchestration

It is intentionally scoped to be practical, explainable, and extendable while still showing the core mechanics behind a DPI engine.
