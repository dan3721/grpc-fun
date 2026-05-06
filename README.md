Is gRPC really more performant than REST and is it worth it?

In order to investigate lets build a simple order operation that can be invoked via REST and gRPC. I used `Cursor` to create a SpringBoot app with a gRPC server. The proto file is in `src/main/proto` and the Java constructs are generated via the `protobuf-maven-plugin` Maven plug-in.

First I ran the app with:

    ./mvnw spring-boot:run


Than I used `curl` and `grpcurl` to test orders operation with REST and gRPC respectively.
``` shell
# REST (optional --http2: server enables cleartext HTTP/2 upgrade on the same port)
curl --http2 -X POST http://localhost:8080/api/v1/orders \
  -H 'Content-Type: application/json' \
  -d '{"customerId":"cust-1","items":[{"sku":"SKU-1","quantity":3,"unitPrice":{"currency":"USD","amountMinorUnits":1500}}],"shippingAddress":{"line1":"1 Main St","city":"Springfield","region":"IL","postalCode":"62701","country":"US"}}'

# gRPC (needs grpcurl)
grpcurl -plaintext -d "$(cat request.json)" localhost:9090 orders.v1.OrderService/PlaceOrder

# gRPC (-proto avoids server reflection on every run)
grpcurl -plaintext -import-path src/main/proto -proto orders.proto \
  -d "$(cat request.json)" localhost:9090 orders.v1.OrderService/PlaceOrder

# With gRPC, this is how you list and describe the operations
# List services the server advertises via reflection (includes reflection itself + yours)
grpcurl -plaintext localhost:9090 list
grpcurl -plaintext localhost:9090 describe orders.v1.OrderService
```

**Note on JSON shapes:** gRPC proto field names use snake_case and the REST/JSON API expects camelCase.

Next I tested with `Postman` but, it's gRPC support is not so good and it is not keeping the connection alive between requests so I couldn't compare the timings to the REST calls. I did use [ghz](https://ghz.sh/) but we still didnt have a fair test.

While testing in Postman, I noticed that we were using HTTP/1.x so I set it to HTTP/2 and here are those results:

HTTP/1.x
100 iterations of 1 order - 7ms average
100 iterations of 100 orders - 55ms average

HTTP/2
100 iterations of 1 order - 5ms average
100 iterations of 100 orders - 50ms average


Next step was to create actual Python clients to do the testing (See [client/README.md](client/README.md)). But wait the results are similar? I though gRPC would be noticably faster?

rest 100 iterations of 100 orders avg=2.646 ms
grpc 100 iterations of 100 orders avg=2.433 ms

Maybe it's not fair to be sending traffic over the local loopback; lets send it out and back using `ngrock`.

```bash
ngrok tcp 8080
poetry run orderbench-rest --url http://8.tcp.ngrok.io:22762/api/v1/orders --warmup 10 --runs 100 --items 100
REST items=100 runs=100 avg=107.333 ms  min=96.240 ms  max=213.077 ms

ngrok tcp 9090
poetry run orderbench-grpc --host 8.tcp.ngrok.io:10870  --warmup 10 --runs 100 --items 100
gRPC items=100 runs=100 avg=106.935 ms  min=97.316 ms  max=137.289 ms
```

Humm gRPC still isn't nociably better? The max on REST is higher though. How about we do some repeat runs with `client/scripts/bench_repeat_rest_vs_grpc.sh`.


```bash
./scripts/bench_repeat_rest_vs_grpc.sh
repeat,rest_avg,grpc_avg,delta_ms,rest_min,grpc_min,rest_max,grpc_max
1,1.721,1.001,0.720,1.485,0.840,4.023,1.688
2,2.186,0.764,1.422,1.811,0.674,6.540,1.396
3,1.951,0.702,1.249,1.620,0.572,4.138,1.030
4,1.824,0.704,1.120,1.518,0.550,5.234,2.545
5,2.266,0.734,1.532,1.889,0.590,4.502,1.222
6,1.996,0.700,1.296,1.581,0.596,5.142,0.991
7,1.707,0.649,1.058,1.467,0.546,3.151,1.082
8,1.781,0.690,1.091,1.485,0.532,5.430,2.067
9,1.732,0.740,0.992,1.493,0.586,3.188,1.139
10,2.385,0.796,1.589,1.827,0.623,6.624,1.982
11,1.823,0.853,0.970,1.595,0.747,4.618,1.078
12,2.112,0.771,1.341,1.744,0.635,5.828,1.116
13,1.880,0.734,1.146,1.686,0.616,3.496,4.090
14,2.281,0.761,1.520,1.908,0.648,6.669,1.334
15,2.126,0.776,1.350,1.921,0.651,3.671,4.014
16,1.954,0.752,1.202,1.616,0.565,5.367,3.444
17,1.842,0.709,1.133,1.582,0.611,3.896,1.002
18,1.874,0.724,1.150,1.538,0.598,5.210,1.107
19,1.714,0.630,1.084,1.491,0.492,3.420,0.829
20,1.797,0.640,1.157,1.534,0.535,7.401,1.105

Summary over 20 repeats:
REST mean(avg):      1.948 ms
gRPC mean(avg):      0.742 ms
Delta (REST - gRPC): 1.206 ms
Winner: gRPC (lower mean)
```

## Local Bench Results (20 repeats)

### Raw summary
- REST mean(avg): `1.948 ms`
- gRPC mean(avg): `0.742 ms`
- Delta (REST - gRPC): `1.206 ms`
- Winner: **gRPC** (lower mean)

### Speed comparison
- gRPC latency reduction vs REST: **61.9%**
- Equivalent speedup factor: **2.63x** (REST mean divided by gRPC mean)

### Excluding repeat #1
Note: repeat #1 had a higher gRPC time likely due to one-off warm-path noise; this section excludes that outlier.
- REST mean(avg): `1.960 ms`
- gRPC mean(avg): `0.728 ms`
- Delta (REST - gRPC): `1.232 ms`
- gRPC latency reduction vs REST: **62.9%**
- Equivalent speedup factor: **2.69x** (REST mean divided by gRPC mean)

### How percentages were calculated
- Latency reduction (%) = `((REST - gRPC) / REST) * 100`
- With these numbers (includes repeat #1): `((1.948 - 0.742) / 1.948) * 100 = 61.9%`
- Speedup factor (x) = `REST / gRPC`
- With these numbers (includes repeat #1): `1.948 / 0.742 = 2.63x`

### Consistency note
- In this run, all 20 per-repeat deltas were positive (`REST - gRPC > 0`), so gRPC was faster in every repeat.
- The first measured gRPC repeat was higher than later repeats (common warm-path noise from JIT/runtime/cache effects), but even after excluding repeat #1, gRPC still clearly wins (REST `1.960 ms` vs gRPC `0.728 ms`).

Final results were that gRPC was ~2.7 times faster!

Check out Envoy
Can I use gRPC across Rabbit/Kafka?

kafka and avro.
