package com.example.app.dto.request;

import com.example.app.entity.OrderStatus;
import java.time.LocalDate;

public record OrderSearchCriteria(LocalDate collectionDate, OrderStatus status, String phone, Long asOf) {
}
