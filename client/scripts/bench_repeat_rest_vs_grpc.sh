#!/usr/bin/env bash
set -euo pipefail

# Repeats REST and gRPC micro-benches and prints per-repeat plus summary stats.
# Run from client/ (or set CLIENT_DIR).

CLIENT_DIR="${CLIENT_DIR:-$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)}"
REPEATS="${REPEATS:-20}"
WARMUP="${WARMUP:-10}"
RUNS="${RUNS:-100}"
ITEMS="${ITEMS:-100}"

REST_URL="${REST_URL:-http://localhost:8080/api/v1/orders}"
GRPC_HOST="${GRPC_HOST:-localhost:9090}"

extract_metric() {
  # usage: extract_metric "$line" "avg|min|max"
  local line="$1" key="$2"
  sed -nE "s/.*${key}=([0-9.]+) ms.*/\1/p" <<< "$line"
}

sum_column() {
  awk '{ s += $1 } END { if (NR > 0) printf "%.3f", s; else print "0.000" }'
}

if ! command -v poetry >/dev/null 2>&1; then
  echo "error: poetry is required in PATH" >&2
  exit 1
fi

cd "$CLIENT_DIR"

echo "repeat,rest_avg,grpc_avg,delta_ms,rest_min,grpc_min,rest_max,grpc_max"
rest_avgs=()
grpc_avgs=()

for i in $(seq 1 "$REPEATS"); do
  rest_line="$(poetry run orderbench-rest --url "$REST_URL" --warmup "$WARMUP" --runs "$RUNS" --items "$ITEMS")"
  grpc_line="$(poetry run orderbench-grpc --host "$GRPC_HOST" --warmup "$WARMUP" --runs "$RUNS" --items "$ITEMS")"

  rest_avg="$(extract_metric "$rest_line" avg)"
  grpc_avg="$(extract_metric "$grpc_line" avg)"
  rest_min="$(extract_metric "$rest_line" min)"
  grpc_min="$(extract_metric "$grpc_line" min)"
  rest_max="$(extract_metric "$rest_line" max)"
  grpc_max="$(extract_metric "$grpc_line" max)"
  delta="$(awk -v r="$rest_avg" -v g="$grpc_avg" 'BEGIN { printf "%.3f", r - g }')"

  rest_avgs+=("$rest_avg")
  grpc_avgs+=("$grpc_avg")

  echo "$i,$rest_avg,$grpc_avg,$delta,$rest_min,$grpc_min,$rest_max,$grpc_max"
done

rest_mean="$(printf "%s\n" "${rest_avgs[@]}" | sum_column | awk -v n="$REPEATS" '{ printf "%.3f", $1 / n }')"
grpc_mean="$(printf "%s\n" "${grpc_avgs[@]}" | sum_column | awk -v n="$REPEATS" '{ printf "%.3f", $1 / n }')"
mean_delta="$(awk -v r="$rest_mean" -v g="$grpc_mean" 'BEGIN { printf "%.3f", r - g }')"

echo
echo "Summary over $REPEATS repeats:"
echo "REST mean(avg):      ${rest_mean} ms"
echo "gRPC mean(avg):      ${grpc_mean} ms"
echo "Delta (REST - gRPC): ${mean_delta} ms"
if awk -v d="$mean_delta" 'BEGIN { exit !(d > 0) }'; then
  echo "Winner: gRPC (lower mean)"
elif awk -v d="$mean_delta" 'BEGIN { exit !(d < 0) }'; then
  echo "Winner: REST (lower mean)"
else
  echo "Winner: tie"
fi
