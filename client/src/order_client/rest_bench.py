from __future__ import annotations

import argparse
import json
import statistics
import time
from pathlib import Path

import httpx

def _shipping_to_rest(a: dict) -> dict:
    out = {
        "line1": a["line1"],
        "city": a["city"],
        "region": a["region"],
        "postalCode": a["postal_code"],
        "country": a["country"],
    }
    line2 = a.get("line2")
    if line2:
        out["line2"] = line2
    return out


DEFAULT_BODY = {
    "customerId": "cust-1",
    "items": [
        {
            "sku": "SKU-1",
            "description": "Widget",
            "quantity": 3,
            "unitPrice": {"currency": "USD", "amountMinorUnits": 1500},
        }
    ],
    "shippingAddress": {
        "line1": "1 Main St",
        "city": "Springfield",
        "region": "IL",
        "postalCode": "62701",
        "country": "US",
    },
}


def build_body(item_count: int) -> dict:
    return {
        "customerId": "cust-1",
        "items": [
            {
                "sku": f"SKU-{i + 1}",
                "description": "Widget",
                "quantity": 3,
                "unitPrice": {"currency": "USD", "amountMinorUnits": 1500},
            }
            for i in range(item_count)
        ],
        "shippingAddress": {
            "line1": "1 Main St",
            "city": "Springfield",
            "region": "IL",
            "postalCode": "62701",
            "country": "US",
        },
    }


def load_body(path: Path | None) -> dict:
    if path is None:
        return DEFAULT_BODY
    data = json.loads(path.read_text(encoding="utf-8"))
    if "customerId" not in data and "customer_id" in data:
        return {
            "customerId": data["customer_id"],
            "items": [
                {
                    "sku": it["sku"],
                    "description": it.get("description", ""),
                    "quantity": it["quantity"],
                    "unitPrice": {
                        "currency": it["unit_price"]["currency"],
                        "amountMinorUnits": it["unit_price"]["amount_minor_units"],
                    },
                }
                for it in data["items"]
            ],
            "shippingAddress": _shipping_to_rest(data["shipping_address"]),
        }
    return data


def main() -> None:
    p = argparse.ArgumentParser(description="REST PlaceOrder micro-bench (reused httpx Client).")
    p.add_argument("--url", default="http://localhost:8080/api/v1/orders")
    p.add_argument("--warmup", type=int, default=2)
    p.add_argument("--runs", type=int, default=10)
    p.add_argument("--items", type=int, default=1, help="Number of line items when not using --body-file")
    p.add_argument(
        "--body-file",
        type=Path,
        default=None,
        help="JSON file (REST camelCase or repo request.json snake_case). If set, --items is ignored.",
    )
    args = p.parse_args()
    if args.items < 1:
        raise SystemExit("--items must be >= 1")

    body = load_body(args.body_file) if args.body_file else build_body(args.items)
    samples: list[float] = []

    with httpx.Client(timeout=30.0, http2=True) as client:
        for _ in range(args.warmup):
            r = client.post(args.url, json=body)
            r.raise_for_status()

        for _ in range(args.runs):
            t0 = time.perf_counter()
            r = client.post(args.url, json=body)
            r.raise_for_status()
            samples.append(time.perf_counter() - t0)

    avg_ms = statistics.mean(samples) * 1000
    print(
        f"REST items={len(body['items'])} runs={args.runs} avg={avg_ms:.3f} ms  "
        f"min={min(samples) * 1000:.3f} ms  max={max(samples) * 1000:.3f} ms"
    )


if __name__ == "__main__":
    main()
