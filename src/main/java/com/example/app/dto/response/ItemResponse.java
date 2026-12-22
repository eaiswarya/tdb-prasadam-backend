package com.example.app.dto.response;

import java.math.BigDecimal;

public record ItemResponse(
        Long id, Long templeId, String name, BigDecimal price, boolean active, Integer dailyLimit) {
}
