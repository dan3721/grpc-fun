# order-client (Poetry)

Two tiny programs that call `PlaceOrder` over **REST** and **gRPC** using **reused connections** (unlike repeated `curl` / `grpcurl` shell invocations), with a simple wall-time average after warmup. The REST client uses **HTTP/2** (`httpx` + `h2`) when the server supports **cleartext HTTP/2** (h2c upgrade); the Java app enables that on Tomcat alongside HTTP/1.1.

## Setup

From this directory:

```bash
poetry install
```

### Regenerate protobuf / gRPC Python (when `orders.proto` changes)

Docker (recommended — matches CI and does not require a local `protoc`):

```bash
./scripts/regen_pb.sh
```

Or, with Poetry + local `grpc_tools.protoc`:

```bash
poetry run python -m grpc_tools.protoc \
  -I../src/main/proto \
  --python_out=src/order_client/pb \
  --grpc_python_out=src/order_client/pb \
  ../src/main/proto/orders.proto
sed -i 's/^import orders_pb2 as/from order_client.pb import orders_pb2 as/' \
  src/order_client/pb/orders_pb2_grpc.py
```

The `sed` step fixes the generated import so it works inside the `order_client.pb` package (see `scripts/regen_pb.sh`).

## Run (Java app must be up)

```bash
poetry run orderbench-rest --runs 50
poetry run orderbench-grpc --runs 50
```

Optional:

```bash
poetry run orderbench-rest --body-file ../request.json --runs 20
poetry run orderbench-grpc --host localhost:9090 --warmup 5 --runs 20
poetry run orderbench-rest --items 100 --runs 50
poetry run orderbench-grpc --items 100 --runs 50
```

Notes:

- `--items` controls synthetic payload size (number of line items) and defaults to `1`.
- `--body-file` (REST client) takes precedence over `--items`.

## Results

### 1 item
```bash


### 100 items
```bash
$ poetry run orderbench-rest --items 100 --runs 100
REST items=100 runs=100 avg=2.886 ms  min=2.451 ms  max=7.411 m
$ poetry run orderbench-grpc --items 100 --runs 100
gRPC items=100 runs=100 avg=1.367 ms  min=0.982 ms  max=15.464 ms
```
53% fastergRPC 


## Layout

| Entry point | What it does |
|-------------|----------------|
| `orderbench-rest` | `httpx.Client` reuse, `POST /api/v1/orders` |
| `orderbench-grpc` | `grpc.insecure_channel` + stub reuse, unary `PlaceOrder` |
