#!/bin/sh
set -eu

HTTP_ADDR="${HTTP_ADDR:-smart-model-catalog:8080}"
GRPC_ADDR="${GRPC_ADDR:-smart-model-catalog:9000}"
MODEL_ID="smoke-k8s-model"
FEATURE_ID="smoke-k8s-feature"

log() { printf '\n[smoke-test] %s\n' "$1"; }
fail() { printf '[smoke-test] ERROR: %s\n' "$1" >&2; exit 1; }

log "Waiting for HTTP readiness"
ready=0
i=0
while [ "$i" -lt 60 ]; do
  if curl --silent --show-error --fail "http://${HTTP_ADDR}/q/health/ready" >/dev/null 2>&1; then
    ready=1
    break
  fi
  i=$((i + 1))
  sleep 2
done
[ "$ready" -eq 1 ] || fail "HTTP readiness endpoint did not become healthy"

log "Waiting for gRPC reflection"
grpc_ready=0
i=0
while [ "$i" -lt 60 ]; do
  if grpcurl -plaintext -max-time 5 "${GRPC_ADDR}" list >/dev/null 2>&1; then
    grpc_ready=1
    break
  fi
  i=$((i + 1))
  sleep 2
done
[ "$grpc_ready" -eq 1 ] || fail "gRPC reflection endpoint did not become available"

grpc() {
  grpcurl -plaintext -max-time 10 -d "$2" "${GRPC_ADDR}" "$1"
}

log "Ensuring SmartModel exists"
if model_json=$(grpc smartcatalog.v1.SmartModelService/GetSmartModel "{\"identifier\":\"$MODEL_ID\"}" 2>/dev/null); then
  printf '%s' "$model_json" | jq -e --arg id "$MODEL_ID" '.model.identifier == $id' >/dev/null ||
    fail "Existing SmartModel response has an unexpected identifier"
else
  grpc smartcatalog.v1.SmartModelService/CreateSmartModel \
    "{\"identifier\":\"$MODEL_ID\",\"name\":\"Kubernetes Smoke Model\",\"type\":\"DEVICE\",\"category\":\"SMOKE_TEST\"}" |
    jq -e --arg id "$MODEL_ID" '.model.identifier == $id' >/dev/null ||
    fail "SmartModel creation failed"
fi

log "Checking SmartModel get and exact-match search"
grpc smartcatalog.v1.SmartModelService/GetSmartModel "{\"identifier\":\"$MODEL_ID\"}" |
  jq -e --arg id "$MODEL_ID" '.model.identifier == $id and .model.name == "Kubernetes Smoke Model"' >/dev/null ||
  fail "SmartModel get verification failed"

grpc smartcatalog.v1.SmartModelService/SearchSmartModels "{\"identifier\":\"$MODEL_ID\",\"type\":\"DEVICE\",\"category\":\"SMOKE_TEST\"}" |
  jq -e --arg id "$MODEL_ID" 'any(.models[]; .identifier == $id)' >/dev/null ||
  fail "SmartModel search verification failed"

log "Ensuring SmartFeature exists"
if feature_json=$(grpc smartcatalog.v1.SmartFeatureService/GetSmartFeature "{\"identifier\":\"$FEATURE_ID\"}" 2>/dev/null); then
  printf '%s' "$feature_json" | jq -e --arg id "$FEATURE_ID" '.feature.identifier == $id' >/dev/null ||
    fail "Existing SmartFeature response has an unexpected identifier"
else
  grpc smartcatalog.v1.SmartFeatureService/CreateSmartFeature \
    "{\"identifier\":\"$FEATURE_ID\",\"smartModelIdentifier\":\"$MODEL_ID\",\"name\":\"Kubernetes Smoke Feature\",\"type\":\"QUERY\",\"category\":\"SMOKE_TEST\"}" |
    jq -e --arg id "$FEATURE_ID" '.feature.identifier == $id' >/dev/null ||
    fail "SmartFeature creation failed"
fi

log "Checking SmartFeature get, search, and model association"
grpc smartcatalog.v1.SmartFeatureService/GetSmartFeature "{\"identifier\":\"$FEATURE_ID\"}" |
  jq -e --arg id "$FEATURE_ID" --arg model "$MODEL_ID" '.feature.identifier == $id and .feature.smart_model_identifier == $model and .feature.name == "Kubernetes Smoke Feature"' >/dev/null ||
  fail "SmartFeature get or association verification failed"

grpc smartcatalog.v1.SmartFeatureService/SearchSmartFeatures "{\"smartModelIdentifier\":\"$MODEL_ID\",\"identifier\":\"$FEATURE_ID\",\"type\":\"QUERY\",\"category\":\"SMOKE_TEST\"}" |
  jq -e --arg id "$FEATURE_ID" 'any(.features[]; .identifier == $id)' >/dev/null ||
  fail "SmartFeature search verification failed"

grpc smartcatalog.v1.SmartModelService/GetSmartModel "{\"identifier\":\"$MODEL_ID\"}" |
  jq -e --arg id "$FEATURE_ID" 'any(.model.features[]; .identifier == $id)' >/dev/null ||
  fail "SmartModel response does not contain the associated SmartFeature"

log "PASS: readiness, gRPC reflection, model/feature CRUD, searches, and association"
