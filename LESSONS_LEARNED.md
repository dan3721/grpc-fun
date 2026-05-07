* gRPC is noticeably more performant than REST in Python client testing (about 2.6x-2.7x faster, or about 62% lower latency).
* gRPC is best for service-to-service communication, or where the client supports gRPC natively.
* REST outperforms gRPC in browser/SPA scenarios because browsers do not support native gRPC over HTTP/2, which requires gRPC-Web and Envoy.
* gRPC carries both the benefits and the maintenance cost of `.proto` files.
