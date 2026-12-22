package com.example.app.dto.response;

import com.example.app.entity.CollectionCounter;
import com.example.app.entity.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record OrderResponse(
        Long id,
        Long templeId,
        String devoteeName,
        String phone,
        CollectionCounter counter,
        LocalDate collectionDate,
        OrderStatus status,
        BigDecimal total,
        Instant placedAt,
        Instant cancelledAt,
        List<OrderLineResponse> lines) {
}
