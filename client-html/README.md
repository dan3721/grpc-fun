# client-html

Standalone browser benchmark for `orders` REST JSON vs gRPC-Web, with Envoy in Docker.

## What this includes

- `index.html` + `src/main.ts`: benchmark UI and logic
- REST timing includes JSON parse cost
- gRPC-Web timing includes protobuf decode to JSON
- Stats reported: `min`, `max`, `average`, `p95`, throughput, and error counts
- `docker-compose.yml` + `envoy.yaml`: local Envoy proxy for gRPC-Web

## Prerequisites

- Node.js 20+
- Docker
- `protoc` (Protocol Buffers compiler) installed and available on your PATH

## Directory layout

- `proto/orders.proto`: copied from server proto
- `generated/`: generated TypeScript from proto
- `dist/index.html`: final standalone page after build

## Commands

```bash
npm install
npm run gen:proto
npm run build:single
```

Start Envoy:

```bash
npm run envoy:up
```

Stop Envoy:

```bash
npm run envoy:down
```

## Run flow

1. Start your Spring Boot app (REST on `8080`, gRPC on `9090`).
2. Start Envoy with `npm run envoy:up`.
3. Build the page with `npm run build:single`.
4. Open `dist/index.html` directly in your browser.
5. Use defaults or input your own REST URL, gRPC base URL, iterations, and payload.
6. Set `Line items per order` to generate larger `items` arrays from the payload template.

## Traffic flow

```text
                    REST path
+-----------------------------------------------+
| Standalone benchmark page (dist/index.html)   |
+-----------------------------------------------+
                 |
                 | POST /api/v1/orders  (JSON)
                 v
+-----------------------------------------------+
| Spring Boot app                               |
| REST :8080, gRPC :9090                        |
+-----------------------------------------------+

                   gRPC-Web path
+-----------------------------------------------+
| Standalone benchmark page (dist/index.html)   |
+-----------------------------------------------+
                 |
                 | POST /orders.v1.OrderService/PlaceOrder  (gRPC-Web)
                 v
+-----------------------------------------------+
| Envoy (Docker) :8081                          |
+-----------------------------------------------+
                 |
                 | orders.v1.OrderService/PlaceOrder  (native gRPC over HTTP/2)
                 v
+-----------------------------------------------+
| Spring Boot app gRPC server :9090             |
+-----------------------------------------------+
```

## Open via file URL

- Linux path: `file:///home/danbu/devel/fun/grpc101-fun/client-html/dist/index.html`
- Windows browser into WSL path: `file:///\\\\wsl$\\Ubuntu\\home\\danbu\\devel\\fun\\grpc101-fun\\client-html\\dist\\index.html`
- If your distro name is not `Ubuntu`, replace it in the WSL path.

## Default endpoint values

- REST URL: `http://localhost:8080/api/v1/orders`
- gRPC-Web base URL (Envoy): `http://localhost:8081`

## Observed results and conclusions

Observed from local browser runs on this setup:

- Small payload (1 line item), `iterations=100`, `concurrency=1`, `warmup=9`:
  - REST: avg `~3.63ms`, p95 `~4.30ms`, throughput `~275 rps`
  - gRPC-Web: avg `~5.17ms`, p95 `~6.10ms`, throughput `~193 rps`
- Large payload (1000 line items), `iterations=100`, `concurrency=3`, `warmup=1`:
  - REST: avg `~32.13ms`, p95 `~66.60ms`, throughput `~92 rps`
  - gRPC-Web: avg `~102.92ms`, p95 `~184ms`, throughput `~28.5 rps`

Conclusions for this benchmark environment:

- REST/JSON outperformed gRPC-Web on average latency, p95 latency, and throughput.
- The gap increased significantly as payload size grew.
- Browser parse/decode time was small relative to total request time, so most difference appears in transport/proxy/server-path overhead.
- These results compare browser REST vs browser gRPC-Web (via Envoy), not browser REST vs native backend gRPC clients.

## Notes

- For file-opened pages (`file://`), browser origin is often `null`. Envoy CORS config includes `null` by default.
- If your backend or local security policy blocks this, serve `dist` with a static file server and use `http://localhost` origin instead.
- `npm run envoy:up` captures your current WSL IP and maps `host.docker.internal` to it, so Envoy can consistently reach the gRPC server from Docker.
- Envoy listens on published port `8081`; upstream remains `host.docker.internal:9090`.
