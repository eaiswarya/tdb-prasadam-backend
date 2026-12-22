package com.example.app.mapper;

import com.example.app.dto.response.OrderLineResponse;
import com.example.app.dto.response.OrderResponse;
import com.example.app.dto.response.OrderSummaryResponse;
import com.example.app.entity.OrderLine;
import com.example.app.entity.PrasadamOrder;
import org.springframework.stereotype.Component;

@Component
public class OrderMapper {

    public OrderResponse toResponse(PrasadamOrder order) {
        return new OrderResponse(
                order.getId(),
                order.getTemple().getId(),
                order.getDevoteeName(),
                order.getPhone(),
                order.getCounter(),
                order.getCollectionDate(),
                order.getStatus(),
                order.getTotal(),
                order.getPlacedAt(),
                order.getCancelledAt(),
                order.getLines().stream().map(this::toLineResponse).toList());
    }

    public OrderSummaryResponse toSummary(PrasadamOrder order) {
        return new OrderSummaryResponse(
                order.getId(),
                order.getDevoteeName(),
                order.getPhone(),
                order.getCounter(),
                order.getCollectionDate(),
                order.getStatus(),
                order.getTotal(),
                order.getPlacedAt());
    }

    private OrderLineResponse toLineResponse(OrderLine line) {
        return new OrderLineResponse(
                line.getItem().getId(),
                line.getItem().getName(),
                line.getQuantity(),
                line.getUnitPrice(),
                line.getLineTotal());
    }
}
