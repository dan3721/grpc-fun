package com.example.orders.grpc.v1;

import com.example.orders.api.v1.OrderConfirmation;
import com.example.orders.api.v1.OrderRequest;
import com.example.orders.proto.v1.OrderServiceGrpc;
import com.example.orders.service.OrderService;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * gRPC adapter for {@link OrderService}.
 *
 * <p>Spring gRPC auto-discovers any {@code BindableService} bean and binds it
 * to the embedded gRPC server. {@code OrderServiceImplBase} is generated from
 * {@code orders.proto} and implements {@code BindableService}.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OrderGrpcService extends OrderServiceGrpc.OrderServiceImplBase {

    private final OrderService orderService;
    private final OrderProtoMapper mapper;

    @Override
    public void placeOrder(com.example.orders.proto.v1.OrderRequest request,
                           StreamObserver<com.example.orders.proto.v1.OrderConfirmation> responseObserver) {
        try {
            OrderRequest dto = mapper.toDto(request);
            OrderConfirmation result = orderService.placeOrder(dto);
            responseObserver.onNext(mapper.toProto(result));
            responseObserver.onCompleted();
        } catch (IllegalArgumentException e) {
            log.warn("Invalid PlaceOrder request: {}", e.getMessage());
            responseObserver.onError(
                    Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        } catch (RuntimeException e) {
            log.error("PlaceOrder failed", e);
            responseObserver.onError(
                    Status.INTERNAL.withDescription("internal error").asRuntimeException());
        }
    }
}
