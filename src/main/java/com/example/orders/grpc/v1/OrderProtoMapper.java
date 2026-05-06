package com.example.orders.grpc.v1;

import com.example.orders.api.v1.Address;
import com.example.orders.api.v1.LineItem;
import com.example.orders.api.v1.LineItemTotal;
import com.example.orders.api.v1.Money;
import com.example.orders.api.v1.OrderConfirmation;
import com.example.orders.api.v1.OrderRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Maps between protobuf-generated v1 messages and our Lombok DTOs.
 *
 * <p>Direction-asymmetry is intentional:
 * <ul>
 *   <li>proto -> DTO is fully MapStruct-generated. MapStruct sees the Lombok
 *       {@code @Builder} on the DTO classes via {@code lombok-mapstruct-binding}
 *       and emits builder-based setters.</li>
 *   <li>DTO -> proto uses {@code default} methods because protobuf-generated
 *       classes use {@code newBuilder()} (not the {@code builder()} convention
 *       MapStruct expects); writing it explicitly is clearer than configuring
 *       a custom {@code BuilderProvider} SPI.</li>
 * </ul>
 *
 * <p>{@code repeated} proto fields generate a {@code getXxxList()} accessor,
 * so we map {@code itemsList -> items} explicitly.
 */
@Mapper(componentModel = "spring")
public interface OrderProtoMapper {

    @Mapping(source = "itemsList", target = "items")
    OrderRequest toDto(com.example.orders.proto.v1.OrderRequest proto);

    LineItem toDto(com.example.orders.proto.v1.LineItem proto);

    Address toDto(com.example.orders.proto.v1.Address proto);

    Money toDto(com.example.orders.proto.v1.Money proto);

    default com.example.orders.proto.v1.OrderConfirmation toProto(OrderConfirmation dto) {
        com.example.orders.proto.v1.OrderConfirmation.Builder b =
                com.example.orders.proto.v1.OrderConfirmation.newBuilder();
        if (dto.getOrderId() != null) b.setOrderId(dto.getOrderId());
        if (dto.getCustomerId() != null) b.setCustomerId(dto.getCustomerId());
        if (dto.getLineTotals() != null) {
            for (LineItemTotal lt : dto.getLineTotals()) {
                b.addLineTotals(toProto(lt));
            }
        }
        if (dto.getSubtotal() != null) b.setSubtotal(toProto(dto.getSubtotal()));
        if (dto.getTax() != null) b.setTax(toProto(dto.getTax()));
        if (dto.getGrandTotal() != null) b.setGrandTotal(toProto(dto.getGrandTotal()));
        if (dto.getEstimatedDelivery() != null) b.setEstimatedDelivery(dto.getEstimatedDelivery());
        return b.build();
    }

    default com.example.orders.proto.v1.LineItemTotal toProto(LineItemTotal dto) {
        com.example.orders.proto.v1.LineItemTotal.Builder b =
                com.example.orders.proto.v1.LineItemTotal.newBuilder();
        if (dto.getSku() != null) b.setSku(dto.getSku());
        if (dto.getQuantity() != null) b.setQuantity(dto.getQuantity());
        if (dto.getLineTotal() != null) b.setLineTotal(toProto(dto.getLineTotal()));
        return b.build();
    }

    default com.example.orders.proto.v1.Money toProto(Money dto) {
        com.example.orders.proto.v1.Money.Builder b =
                com.example.orders.proto.v1.Money.newBuilder();
        if (dto.getCurrency() != null) b.setCurrency(dto.getCurrency());
        if (dto.getAmountMinorUnits() != null) b.setAmountMinorUnits(dto.getAmountMinorUnits());
        return b.build();
    }
}
