import { createClient } from "@connectrpc/connect";
import { createGrpcWebTransport } from "@connectrpc/connect-web";
import { create, toJson } from "@bufbuild/protobuf";
import { OrderConfirmationSchema, OrderRequestSchema, OrderService } from "../generated/proto/orders_pb";

type BenchmarkSample = {
  ok: boolean;
  statusOrCode: number;
  totalMs: number;
  parseOrDecodeMs: number;
  error?: string;
};

type Summary = {
  count: number;
  errorCount: number;
  minMs: number;
  maxMs: number;
  avgMs: number;
  p95Ms: number;
  minParseOrDecodeMs: number;
  maxParseOrDecodeMs: number;
  avgParseOrDecodeMs: number;
  p95ParseOrDecodeMs: number;
  throughputRps: number;
};

const DEFAULT_REQUEST = {
  customerId: "cust-101",
  items: [
    {
      sku: "SKU-100",
      description: "Sample item",
      quantity: 2,
      unitPrice: {
        currency: "USD",
        amountMinorUnits: "1299"
      }
    }
  ],
  shippingAddress: {
    line1: "123 Demo Street",
    line2: "Unit 4",
    city: "Springfield",
    region: "MA",
    postalCode: "01103",
    country: "US"
  }
};

const requestJsonEl = document.getElementById("requestJson") as HTMLTextAreaElement;
const runButtonEl = document.getElementById("runButton") as HTMLButtonElement;
const resultsEl = document.getElementById("results") as HTMLPreElement;

requestJsonEl.value = JSON.stringify(DEFAULT_REQUEST, null, 2);

const percentile = (values: number[], fraction: number): number => {
  if (values.length === 0) {
    return 0;
  }
  const sorted = [...values].sort((a, b) => a - b);
  const index = Math.min(sorted.length - 1, Math.ceil(fraction * sorted.length) - 1);
  return sorted[index];
};

const summarize = (samples: BenchmarkSample[], elapsedMs: number): Summary => {
  const totals = samples.map((sample) => sample.totalMs);
  const parseDecode = samples.map((sample) => sample.parseOrDecodeMs);
  const totalSum = totals.reduce((acc, value) => acc + value, 0);
  const parseDecodeSum = parseDecode.reduce((acc, value) => acc + value, 0);

  return {
    count: samples.length,
    errorCount: samples.filter((sample) => !sample.ok).length,
    minMs: Math.min(...totals),
    maxMs: Math.max(...totals),
    avgMs: totalSum / totals.length,
    p95Ms: percentile(totals, 0.95),
    minParseOrDecodeMs: Math.min(...parseDecode),
    maxParseOrDecodeMs: Math.max(...parseDecode),
    avgParseOrDecodeMs: parseDecodeSum / parseDecode.length,
    p95ParseOrDecodeMs: percentile(parseDecode, 0.95),
    throughputRps: samples.length / (elapsedMs / 1000)
  };
};

const runWithConcurrency = async <T>(
  iterations: number,
  concurrency: number,
  taskFactory: () => Promise<T>
): Promise<T[]> => {
  const results = new Array<T>(iterations);
  let next = 0;

  const worker = async () => {
    while (true) {
      const index = next;
      next += 1;
      if (index >= iterations) {
        return;
      }
      results[index] = await taskFactory();
    }
  };

  const workerCount = Math.min(iterations, concurrency);
  await Promise.all(Array.from({ length: workerCount }, worker));
  return results;
};

const runRestCall = async (restUrl: string, payload: unknown): Promise<BenchmarkSample> => {
  const t0 = performance.now();
  try {
    const response = await fetch(restUrl, {
      method: "POST",
      headers: {
        "content-type": "application/json"
      },
      body: JSON.stringify(payload)
    });

    const raw = await response.text();
    const parseStart = performance.now();
    JSON.parse(raw);
    const parseEnd = performance.now();
    const t1 = performance.now();

    return {
      ok: response.ok,
      statusOrCode: response.status,
      totalMs: t1 - t0,
      parseOrDecodeMs: parseEnd - parseStart
    };
  } catch (error) {
    const t1 = performance.now();
    return {
      ok: false,
      statusOrCode: -1,
      totalMs: t1 - t0,
      parseOrDecodeMs: 0,
      error: String(error)
    };
  }
};

const toBigInt = (value: unknown): bigint => {
  if (typeof value === "string") {
    return BigInt(value);
  }
  if (typeof value === "number") {
    return BigInt(Math.trunc(value));
  }
  return BigInt(0);
};

const buildItems = (lineItemCount: number, templateItems: any[]): any[] => {
  const baseItem = templateItems.length > 0
    ? templateItems[0]
    : {
        sku: "SKU-100",
        description: "Sample item",
        quantity: 1,
        unitPrice: {
          currency: "USD",
          amountMinorUnits: "1000"
        }
      };

  return Array.from({ length: lineItemCount }, (_, index) => ({
    ...baseItem,
    sku: `${baseItem.sku ?? "SKU"}-${String(index + 1).padStart(3, "0")}`
  }));
};

const buildPayload = (inputPayload: any, lineItemCount: number): any => {
  const templateItems = Array.isArray(inputPayload.items) ? inputPayload.items : [];
  return {
    ...inputPayload,
    items: buildItems(lineItemCount, templateItems)
  };
};

const runGrpcWebCall = async (grpcBaseUrl: string, payload: any): Promise<BenchmarkSample> => {
  const transport = createGrpcWebTransport({
    baseUrl: grpcBaseUrl
  });
  const client = createClient(OrderService, transport);

  const request = create(OrderRequestSchema, {
    customerId: payload.customerId ?? "",
    items: Array.isArray(payload.items)
      ? payload.items.map((item: any) => ({
          sku: item.sku ?? "",
          description: item.description ?? "",
          quantity: Number(item.quantity ?? 0),
          unitPrice: item.unitPrice
            ? {
                currency: item.unitPrice.currency ?? "",
                amountMinorUnits: toBigInt(item.unitPrice.amountMinorUnits)
              }
            : undefined
        }))
      : [],
    shippingAddress: payload.shippingAddress
      ? {
          line1: payload.shippingAddress.line1 ?? "",
          line2: payload.shippingAddress.line2 ?? "",
          city: payload.shippingAddress.city ?? "",
          region: payload.shippingAddress.region ?? "",
          postalCode: payload.shippingAddress.postalCode ?? "",
          country: payload.shippingAddress.country ?? ""
        }
      : undefined
  });

  const t0 = performance.now();
  try {
    const response = await client.placeOrder(request);
    const decodeStart = performance.now();
    toJson(OrderConfirmationSchema, response);
    const decodeEnd = performance.now();
    const t1 = performance.now();

    return {
      ok: true,
      statusOrCode: 0,
      totalMs: t1 - t0,
      parseOrDecodeMs: decodeEnd - decodeStart
    };
  } catch (error: any) {
    const t1 = performance.now();
    const rawCode = error?.code;
    return {
      ok: false,
      statusOrCode: typeof rawCode === "number" ? rawCode : -1,
      totalMs: t1 - t0,
      parseOrDecodeMs: 0,
      error: String(error)
    };
  }
};

const runProtocol = async (
  protocolName: "rest" | "grpcWeb",
  iterations: number,
  concurrency: number,
  warmup: number,
  runner: () => Promise<BenchmarkSample>
) => {
  for (let i = 0; i < warmup; i += 1) {
    await runner();
  }

  const t0 = performance.now();
  const samples = await runWithConcurrency(iterations, concurrency, runner);
  const t1 = performance.now();
  const errors = samples.filter((sample) => !sample.ok).slice(0, 5);

  return {
    protocol: protocolName,
    summary: summarize(samples, t1 - t0),
    sampleErrors: errors
  };
};

runButtonEl.addEventListener("click", async () => {
  runButtonEl.disabled = true;
  resultsEl.textContent = "Running benchmark...";

  try {
    const restUrl = (document.getElementById("restUrl") as HTMLInputElement).value.trim();
    const grpcBaseUrl = (document.getElementById("grpcBaseUrl") as HTMLInputElement).value.trim();
    const mode = (document.getElementById("mode") as HTMLSelectElement).value;
    const iterations = Number((document.getElementById("iterations") as HTMLInputElement).value);
    const concurrency = Number((document.getElementById("concurrency") as HTMLInputElement).value);
    const warmup = Number((document.getElementById("warmup") as HTMLInputElement).value);
    const lineItemCount = Number((document.getElementById("lineItemCount") as HTMLInputElement).value);
    const inputPayload = JSON.parse(requestJsonEl.value);

    if (!Number.isInteger(iterations) || iterations < 1) {
      throw new Error("Iterations must be an integer >= 1");
    }
    if (!Number.isInteger(concurrency) || concurrency < 1) {
      throw new Error("Concurrency must be an integer >= 1");
    }
    if (!Number.isInteger(warmup) || warmup < 0) {
      throw new Error("Warmup must be an integer >= 0");
    }
    if (!Number.isInteger(lineItemCount) || lineItemCount < 1) {
      throw new Error("Line items per order must be an integer >= 1");
    }
    if ((mode === "both" || mode === "rest") && !restUrl) {
      throw new Error("REST URL is required");
    }
    if ((mode === "both" || mode === "grpc") && !grpcBaseUrl) {
      throw new Error("gRPC-Web base URL is required");
    }

    const payload = buildPayload(inputPayload, lineItemCount);

    const output: Record<string, unknown> = {
      timestamp: new Date().toISOString(),
      config: {
        mode,
        iterations,
        concurrency,
        warmup,
        lineItemCount,
        restUrl,
        grpcBaseUrl
      }
    };

    if (mode === "both" || mode === "rest") {
      output.rest = await runProtocol("rest", iterations, concurrency, warmup, () =>
        runRestCall(restUrl, payload)
      );
    }
    if (mode === "both" || mode === "grpc") {
      output.grpcWeb = await runProtocol("grpcWeb", iterations, concurrency, warmup, () =>
        runGrpcWebCall(grpcBaseUrl, payload)
      );
    }

    resultsEl.textContent = JSON.stringify(output, null, 2);
  } catch (error) {
    resultsEl.textContent = `Error: ${String(error)}`;
  } finally {
    runButtonEl.disabled = false;
  }
});
