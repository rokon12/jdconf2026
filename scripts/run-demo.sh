#!/usr/bin/env bash
set -euo pipefail

if [ "$#" -ne 1 ]; then
  echo "Usage: $0 <stage-number>"
  echo ""
  echo "Stages:"
  echo "  1  Naive LLM          — no RAG, no tools, no guardrails"
  echo "  2  Basic RAG          — retrieval on, hybrid off"
  echo "  3  Hybrid retrieval   — retrieval on, hybrid on"
  echo "  4  Tool calling       — tools enabled"
  echo "  5  Observability      — same as 4 (use Grafana)"
  echo "  6  Reliability        — guardrails on, JSON mode, fallback"
  exit 1
fi

stage="$1"

# Defaults — everything off
export FEATURES_RAG="false"
export FEATURES_HYBRID="false"
export FEATURES_OBSERVABILITY="false"
export FEATURES_GUARDRAILS="false"
export FEATURES_TOOLS_READ="false"
export FEATURES_TOOLS_WRITE="false"
export STORE_ASSISTANT_AI_RESPONSE_MODE="TEXT"
export STORE_ASSISTANT_DEMO_STAGE="stage-${stage}"

case "${stage}" in
  1)
    echo "Stage 1: Naive LLM — the LLM confidently lies"
    ;;
  2)
    echo "Stage 2: Basic RAG — grounding with policy corpus"
    export FEATURES_RAG="true"
    ;;
  3)
    echo "Stage 3: Hybrid retrieval — precision through metadata"
    export FEATURES_RAG="true"
    export FEATURES_HYBRID="true"
    export STORE_ASSISTANT_RAG_HYBRID_ENABLED="true"
    ;;
  4)
    echo "Stage 4: Tool calling — the LLM gets hands"
    export FEATURES_RAG="true"
    export FEATURES_HYBRID="true"
    export STORE_ASSISTANT_RAG_HYBRID_ENABLED="true"
    export FEATURES_TOOLS_READ="true"
    ;;
  5)
    echo "Stage 5: Observability — what you can't see will hurt you"
    export FEATURES_RAG="true"
    export FEATURES_HYBRID="true"
    export STORE_ASSISTANT_RAG_HYBRID_ENABLED="true"
    export FEATURES_TOOLS_READ="true"
    export FEATURES_OBSERVABILITY="true"
    ;;
  6)
    echo "Stage 6: Reliability — production-grade at last"
    export FEATURES_RAG="true"
    export FEATURES_HYBRID="true"
    export STORE_ASSISTANT_RAG_HYBRID_ENABLED="true"
    export FEATURES_TOOLS_READ="true"
    export FEATURES_TOOLS_WRITE="true"
    export FEATURES_OBSERVABILITY="true"
    export FEATURES_GUARDRAILS="true"
    export STORE_ASSISTANT_AI_RESPONSE_MODE="JSON"
    ;;
  *)
    echo "Unknown stage: ${stage}. Expected 1-6."
    exit 1
    ;;
esac

echo ""
echo "  features.rag          = ${FEATURES_RAG}"
echo "  features.hybrid       = ${FEATURES_HYBRID}"
echo "  features.tools.read   = ${FEATURES_TOOLS_READ}"
echo "  features.guardrails   = ${FEATURES_GUARDRAILS}"
echo "  response-mode         = ${STORE_ASSISTANT_AI_RESPONSE_MODE}"
echo ""

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "${repo_root}"
exec ./scripts/run-local.sh
