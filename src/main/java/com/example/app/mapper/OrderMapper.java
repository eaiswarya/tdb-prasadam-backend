package com.example.app.mapper;

import com.example.app.dto.response.OrderLineResponse;
import com.example.app.dto.response.OrderResponse;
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
                order.getLines().stream().map(this::toLineResponse).toList());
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
