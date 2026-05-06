#!/usr/bin/env bash
# Regenerate Python protobuf + gRPC stubs from ../src/main/proto/orders.proto
# Requires: docker
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
CLIENT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

docker run --rm \
  -v "${ROOT}:/src" \
  -w /src \
  python:3.12-slim bash -c "
    pip install -q 'grpcio-tools==1.66.2' &&
    python -m grpc_tools.protoc \
      -Isrc/main/proto \
      --python_out=client/src/order_client/pb \
      --grpc_python_out=client/src/order_client/pb \
      src/main/proto/orders.proto
  "

# Make generated imports work inside the Poetry package layout
sed -i 's/^import orders_pb2 as/from order_client.pb import orders_pb2 as/' \
  "${CLIENT}/src/order_client/pb/orders_pb2_grpc.py"

echo "Regenerated: ${CLIENT}/src/order_client/pb/orders_pb2*.py"
