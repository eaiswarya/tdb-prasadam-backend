package com.example.app.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DailyCollectionResponse(
        Long templeId,
        LocalDate date,
        String timeZone,
        BigDecimal totalAmount,
        List<ItemCollectionResponse> items) {
}
