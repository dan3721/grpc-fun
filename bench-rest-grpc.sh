#!/usr/bin/env bash
#
# Compares wall time of REST (curl) vs gRPC (grpcurl) over loopback.
#
# grpcurl does NOT keep a reusable channel across separate process invocations.
# Each timed grpcurl run pays TCP + HTTP/2 setup (and previously reflection, if
# you did not pass -proto). For production-like numbers use a pooled client or
# a load tool (e.g. ghz). See: https://github.com/fullstorydev/grpcurl/issues/491
#
set -euo pipefail

# Config
RUNS="${RUNS:-10}"
WARMUP="${WARMUP:-2}"
BASE_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REQUEST_JSON="${BASE_DIR}/request.json"
GRPC_PROTO_DIR="${GRPC_PROTO_DIR:-${BASE_DIR}/src/main/proto}"
GRPC_PROTO_FILE="${GRPC_PROTO_FILE:-orders.proto}"

REST_URL="${REST_URL:-http://localhost:8080/api/v1/orders}"
REST_JSON='{"customerId":"cust-1","items":[{"sku":"SKU-1","quantity":3,"unitPrice":{"currency":"USD","amountMinorUnits":1500}}],"shippingAddress":{"line1":"1 Main St","city":"Springfield","region":"IL","postalCode":"62701","country":"US"}}'

GRPC_HOST="${GRPC_HOST:-localhost:9090}"
GRPC_METHOD="${GRPC_METHOD:-orders.v1.OrderService/PlaceOrder}"

need_files() {
  if [[ ! -f "$REQUEST_JSON" ]]; then
    echo "error: missing $REQUEST_JSON" >&2
    exit 1
  fi
  if [[ ! -f "${GRPC_PROTO_DIR}/${GRPC_PROTO_FILE}" ]]; then
    echo "error: missing proto ${GRPC_PROTO_DIR}/${GRPC_PROTO_FILE}" >&2
    exit 1
  fi
}

# Shared grpcurl args (no reflection: use local .proto)
grpcurl_base() {
  grpcurl -plaintext \
    -import-path "$GRPC_PROTO_DIR" \
    -proto "$GRPC_PROTO_FILE" \
    "$@"
}

# One REST call; prints wall time in seconds (float) to stdout only
time_rest() {
  curl -sS --http2 -o /dev/null -w '%{time_total}' -X POST "$REST_URL" \
    -H 'Content-Type: application/json' \
    -d "$REST_JSON"
}

# One gRPC call; prints wall time in seconds (float) to stdout only
time_grpc() {
  need_files
  local start end
  start="$(date +%s%N)"
  grpcurl_base -d "$(cat "$REQUEST_JSON")" "$GRPC_HOST" "$GRPC_METHOD" >/dev/null
  end="$(date +%s%N)"
  awk -v s="$start" -v e="$end" 'BEGIN { printf "%.9f", (e - s) / 1e9 }'
}

warmup() {
  local label=$1 n=$2 fn=$3 i
  echo "warmup: $label x$n" >&2
  for ((i = 1; i <= n; i++)); do
    "$fn" >/dev/null
  done
}

# Human-readable progress on stderr; last line on stdout is the average (seconds, float).
# args: label function_name
bench() {
  local label=$1 fn=$2
  local i t sum=0 min="" max=""
  echo "bench:  $label x$RUNS" >&2
  for ((i = 1; i <= RUNS; i++)); do
    t="$($fn)"
    sum="$(awk -v a="$sum" -v b="$t" 'BEGIN{printf "%.12f", a+b}')"
    if [[ -z "$min" ]] || awk -v t="$t" -v m="$min" 'BEGIN{exit !(t<m)}'; then min="$t"; fi
    if [[ -z "$max" ]] || awk -v t="$t" -v m="$max" 'BEGIN{exit !(t>m)}'; then max="$t"; fi
  done
  local avg
  avg="$(awk -v s="$sum" -v n="$RUNS" 'BEGIN{printf "%.9f", s/n}')"
  printf '  avg=%ss  min=%ss  max=%ss\n' "$avg" "$min" "$max" >&2
  echo "$avg"
}

need_files

echo "=== bench REST vs gRPC ===" >&2
echo "RUNS=$RUNS WARMUP=$WARMUP" >&2
echo "rest: $REST_URL" >&2
echo "grpc: $GRPC_HOST $GRPC_METHOD" >&2
echo "proto: -import-path $GRPC_PROTO_DIR -proto $GRPC_PROTO_FILE" >&2
echo >&2

warmup "REST" "$WARMUP" time_rest
warmup "gRPC" "$WARMUP" time_grpc
echo >&2

avg_rest="$(bench "REST (curl)" time_rest)"
avg_grpc="$(bench "gRPC (grpcurl)" time_grpc)"
echo >&2

echo "=== summary (average wall time, lower is faster) ===" >&2
printf "REST avg:  %ss\n" "$avg_rest" >&2
printf "gRPC avg:  %ss\n" "$avg_grpc" >&2
if awk -v a="$avg_rest" -v b="$avg_grpc" 'BEGIN{exit !(a<b)}'; then
  echo "Winner on average: REST" >&2
elif awk -v a="$avg_rest" -v b="$avg_grpc" 'BEGIN{exit !(b<a)}'; then
  echo "Winner on average: gRPC" >&2
else
  echo "Roughly tied on average" >&2
fi
