from __future__ import annotations

import argparse
import statistics
import time

import grpc

from order_client.pb import orders_pb2, orders_pb2_grpc


def build_request(item_count: int) -> orders_pb2.OrderRequest:
    return orders_pb2.OrderRequest(
        customer_id="cust-1",
        items=[
            orders_pb2.LineItem(
                sku=f"SKU-{i + 1}",
                description="Widget",
                quantity=3,
                unit_price=orders_pb2.Money(currency="USD", amount_minor_units=1500),
            )
            for i in range(item_count)
        ],
        shipping_address=orders_pb2.Address(
            line1="1 Main St",
            city="Springfield",
            region="IL",
            postal_code="62701",
            country="US",
        ),
    )


def main() -> None:
    p = argparse.ArgumentParser(description="gRPC PlaceOrder micro-bench (reused channel + stub).")
    p.add_argument("--host", default="localhost:9090")
    p.add_argument("--warmup", type=int, default=2)
    p.add_argument("--runs", type=int, default=10)
    p.add_argument("--items", type=int, default=1, help="Number of line items in OrderRequest")
    args = p.parse_args()
    if args.items < 1:
        raise SystemExit("--items must be >= 1")

    req = build_request(args.items)
    samples: list[float] = []

    with grpc.insecure_channel(args.host) as channel:
        stub = orders_pb2_grpc.OrderServiceStub(channel)
        for _ in range(args.warmup):
            stub.PlaceOrder(req)

        for _ in range(args.runs):
            t0 = time.perf_counter()
            stub.PlaceOrder(req)
            samples.append(time.perf_counter() - t0)

    avg_ms = statistics.mean(samples) * 1000
    print(
        f"gRPC items={len(req.items)} runs={args.runs} avg={avg_ms:.3f} ms  "
        f"min={min(samples) * 1000:.3f} ms  max={max(samples) * 1000:.3f} ms"
    )


if __name__ == "__main__":
    main()
