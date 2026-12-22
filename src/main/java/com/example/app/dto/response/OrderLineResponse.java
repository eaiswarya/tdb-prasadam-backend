package com.example.app.dto.response;

import java.math.BigDecimal;

public record OrderLineResponse(Long itemId, String itemName, int quantity, BigDecimal unitPrice, BigDecimal lineTotal) {
}
