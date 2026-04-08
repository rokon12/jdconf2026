# Store Assistant Demo

This repository hosts the staged "AI Store Assistant" backend demo described in [specs.md](./specs.md). The project is organized as a Spring Boot multi-module build so each talk stage can add capability without reshaping the foundation.

## Modules

- `modules/app`: Spring Boot HTTP application and runtime configuration
- `modules/domain`: domain DTOs and service layer contracts/stubs
- `modules/rag`: LangChain4j-based retrieval wiring, corpus ingestion, and embedding-store configuration
- `modules/tools`: bounded tool facade over domain services
- `modules/observability`: request correlation, metrics, and logging helpers
- `modules/eval`: golden-dataset evaluation runner and report generation

## Demo Stages

The same codebase is presented as a staged evolution:

| Stage | Capability | What Changes |
|---|---|---|
| 1 | Naive chat | The model answers without grounding and can hallucinate |
| 2 | Basic RAG | Policy documents are retrieved and injected into the prompt |
| 3 | Hybrid retrieval + eval | Dense + lexical retrieval, region filtering, and offline quality checks |
| 4 | Tool calling | The assistant can query live order, inventory, and pricing data |
| 5 | Observability | Request correlation, metrics, logs, traces, and eval reporting |
| 6 | Guardrails + reliability | Prompt injection checks, write-intent gating, fallback model, safe refusal |

This stage map is the backbone for both the talk and the live demo.

## Quickstart

1. Start local infrastructure:

```bash
docker compose -f docker/compose.yaml up -d
```

2. Run the application:

```bash
./scripts/run-local.sh
```

3. Inspect the bootstrap endpoint:

```bash
curl http://localhost:8080/assistant/info
```

4. Inspect the retrieval debug endpoint:

```bash
curl "http://localhost:8080/assistant/retrieve?query=Can%20I%20return%20opened%20headphones%20in%20Canada%3F&region=CA"
```

5. Inspect observability surfaces:

```bash
curl -i "http://localhost:8080/assistant/retrieve?query=Can%20I%20return%20opened%20headphones%20in%20Canada%3F&region=CA"
curl http://localhost:8080/actuator/prometheus
```

6. Open the observability backends:

```text
Grafana:    http://localhost:3000   (admin / admin)
Prometheus: http://localhost:9090
Loki:       http://localhost:3100
Tempo:      http://localhost:3200
```

7. To enable grounded chat and tool-calling, opt in explicitly and provide an API key:

```bash
export STORE_ASSISTANT_AI_ENABLED=true
export OPENAI_API_KEY=your-key
curl "http://localhost:8080/assistant/chat?message=Can%20I%20return%20opened%20headphones%20in%20Canada%3F&region=CA"
curl "http://localhost:8080/assistant/chat?message=Where%20is%20order%20100045%3F&region=CA"
curl "http://localhost:8080/assistant/chat?message=What%20is%20the%20price%20of%20HDPH-100%20in%20Canada%3F&region=CA"
```

## Phase 2 Demo Endpoints

With the app running, these seeded endpoints should return deterministic data:

```bash
curl http://localhost:8080/store/orders/100048
curl "http://localhost:8080/store/inventory/HDPH-100?region=CA"
curl "http://localhost:8080/store/prices/HDPH-100?region=CA"
curl http://localhost:8080/store/products/HDPH-100
```

## Phase 4 Retrieval Endpoint

Phase 4 uses LangChain4j's native retrieval flow:

- policy markdown is loaded from `policy-corpus/`
- documents are chunked with `DocumentSplitters.recursive(300, 40)`
- chunks are embedded into an in-memory `EmbeddingStore<TextSegment>`
- chat is wired with `AiServices.builder(...).contentRetriever(...)`

With the app running, the retrieval debug path should return grounded policy chunks:

```bash
curl "http://localhost:8080/assistant/retrieve?query=When%20does%20UK%20express%20shipping%20arrive%3F&region=UK"
curl "http://localhost:8080/assistant/retrieve?query=Can%20I%20return%20opened%20headphones%20in%20Canada%3F&region=CA"
```

The retrieval debug response now also explains why a chunk appeared:

- top-level `mode`: `dense` or `hybrid`
- top-level `explanation`: how to read the debug metadata
- `documents[*].metadata.retrievalMode`: `dense`, `lexical`, or `dense+lexical`
- `documents[*].metadata.denseRank`: original dense retrieval rank when present
- `documents[*].metadata.lexicalRank`: original lexical retrieval rank when present

Useful defaults in the current demo:

- `store-assistant.rag.top-k=5`
- `store-assistant.rag.min-score=0.6`
- `features.rag=true`
- `store-assistant.ai.enabled=false`

## Phase 3 Demo Modes

This repo is cumulative, so the clean way to present Phase 3 is to run the app in a Phase 3 mode rather than checking out a separate code snapshot.

Use the dedicated launcher:

```bash
./scripts/run-stage3.sh vector
./scripts/run-stage3.sh hybrid
./scripts/run-stage3.sh pgvector
```

Modes:

- `vector`: dense retrieval only
- `hybrid`: dense + lexical retrieval with RRF fusion
- `pgvector`: hybrid mode with the dense side backed by the local Docker Postgres/pgvector instance

The launcher sets the demo stage label to `phase-3-hybrid-retrieval`, so `/assistant/info` matches the segment you are presenting.

Useful comparison prompts:

```bash
curl "http://localhost:8080/assistant/retrieve?query=Tell%20me%20about%20SKU%20HDPH-100.&region=CA"
curl "http://localhost:8080/assistant/retrieve?query=When%20does%20UK%20express%20delivery%20arrive%3F&region=UK"
curl "http://localhost:8080/assistant/retrieve?query=Can%20I%20return%20opened%20headphones%20in%20Canada%20after%2020%20days%3F&region=CA"
```

For the `pgvector` mode, start Docker first:

```bash
docker compose -f docker/compose.yaml up -d postgres
```

## Phase 5 Read-Only Tools

Phase 5 adds LangChain4j tools over the deterministic backend:

- `getOrderStatus(orderId)`
- `getInventory(sku, region)`
- `getPrice(sku, region)`

These tools are exposed from `modules/tools` and registered through `AiServices.builder(...).tools(...)`. They are read-only and use the existing domain services instead of duplicating backend logic.

With AI enabled, these prompts should cause tool-backed answers rather than guesses:

```bash
curl "http://localhost:8080/assistant/chat?message=Where%20is%20order%20100045%3F&region=CA"
curl "http://localhost:8080/assistant/chat?message=Is%20HDPH-100%20in%20stock%20in%20Canada%3F&region=CA"
curl "http://localhost:8080/assistant/chat?message=What%20is%20the%20price%20of%20HDPH-100%20in%20Canada%3F&region=CA"
```

## Phase 5 Observability And Eval

Phase 5 adds request correlation, observability, and evaluation around the assistant flow:

- every request gets an `X-Request-Id` response header
- `/assistant/chat` and `/assistant/retrieve` include `requestId` in their JSON payloads
- `@Observed` drives chat, retrieval, and tool spans/timers through Spring AOP rather than manual wrapper code
- retrieval outcome counters and document-count summaries are recorded alongside the timings
- LangChain4j model calls emit provider/model/token metrics through a dedicated `ChatModelListener`
- retrieval queries and tool calls are logged with request IDs for correlation
- Prometheus metrics are exposed through `/actuator/prometheus`
- the app writes logs to `logs/store-assistant.log`
- Promtail ships app logs to Loki
- Prometheus scrapes the app metrics endpoint
- Tempo receives traces through the OTel collector
- Grafana is provisioned with Prometheus, Loki, and Tempo datasources

Useful metric names in the current demo:

- `store_assistant_chat_latency_seconds`
- `store_assistant_retrieval_latency_seconds`
- `store_assistant_tool_latency_seconds`
- `store_assistant_retrieval_requests_total`
- `store_assistant_retrieval_documents`
- `store_assistant_tokens`

Useful demo checks:

```bash
curl -i "http://localhost:8080/assistant/retrieve?query=Can%20I%20return%20opened%20headphones%20in%20Canada%3F&region=CA"
curl -H "X-Request-Id: talk-demo-001" -i "http://localhost:8080/assistant/retrieve?query=How%20long%20does%20shipping%20take%20in%20Canada%3F&region=CA"
curl http://localhost:8080/actuator/prometheus | rg "store_assistant_(chat|retrieval|tool)_latency"
curl http://localhost:8080/actuator/prometheus | rg "store_assistant_(retrieval_requests_total|retrieval_documents|tokens)"
curl http://localhost:9090/-/ready
curl http://localhost:3100/ready
curl http://localhost:3200/ready
```

In Grafana, the provisioned `Store Assistant Overview` dashboard should show:

- assistant latency from Prometheus
- assistant throughput from Prometheus
- application logs from Loki

Use `Explore` with the `Tempo` datasource to inspect traces for a specific request.

Run the deterministic retrieval eval locally:

```bash
./scripts/run-eval.sh
cat modules/eval/target/evaluation-report.json
```

## Stage Flags

The baseline feature toggles live in [`application.yml`](./modules/app/src/main/resources/application.yml).

- `features.rag`
- `features.hybrid`
- `features.tools.write`
- `features.observability`
- `features.guardrails`

## Repo Assets

- `policy-corpus/`: seed documents for later ingestion work
- `datasets/golden.jsonl`: starter golden dataset entry
- `docker/`: postgres + observability local infrastructure
- `scripts/`: local run helpers
- `docs/`: runbooks for demo workflow and rehearsal

## Demo Workflow

Do not demo from `main`. Keep `main` for ongoing development and use dedicated `demo/phase-*` branches plus local worktrees for rehearsal.

Primary references:

- [`docs/demo-workflow.md`](./docs/demo-workflow.md)
- [`scripts/setup-demo-worktrees.sh`](./scripts/setup-demo-worktrees.sh)
- [`scripts/run-phase.sh`](./scripts/run-phase.sh)

## Current State

Phase 5 now includes LangChain4j-backed local policy retrieval, read-only tools over live order/inventory/pricing data, `@Observed`-based telemetry for chat/retrieval/tools, model-level token and inference metrics via a LangChain4j listener, and a working golden-dataset eval runner that writes `modules/eval/target/evaluation-report.json`. Chat remains opt-in, so you can demo retrieval and observability separately from the model path, then turn on tool-calling when you want the assistant to stop guessing operational facts.

Current implementation note: the local in-process embedding model is `AllMiniLmL6V2EmbeddingModel`, loaded from the cached LangChain4j embeddings artifact available in this environment.

The `demo/phase-*` branches can start from the same checkpoint and then diverge as each phase becomes runnable. Backport shared fixes with `git cherry-pick` instead of demoing directly from `main`.
