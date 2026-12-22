package com.example.app.dto.response;

import java.math.BigDecimal;

public record ItemCollectionResponse(Long itemId, String itemName, Long quantity, Long orderCount, BigDecimal amount) {
}
