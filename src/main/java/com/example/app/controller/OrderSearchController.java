package com.example.app.controller;

import com.example.app.dto.request.OrderSearchCriteria;
import com.example.app.dto.response.OrderSummaryResponse;
import com.example.app.dto.response.PageResponse;
import com.example.app.entity.OrderStatus;
import com.example.app.service.OrderSearchService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Order search")
public class OrderSearchController {

    private final OrderSearchService orderSearchService;

    public OrderSearchController(OrderSearchService orderSearchService) {
        this.orderSearchService = orderSearchService;
    }

    @GetMapping("/api/temples/{templeId}/orders")
    public PageResponse<OrderSummaryResponse> search(
            @PathVariable Long templeId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate collectionDate,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) @Pattern(regexp = "^\\d{10}$", message = "must be 10 digits") String phone,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(required = false) @Positive Long asOf) {
        return orderSearchService.search(
                templeId, new OrderSearchCriteria(collectionDate, status, phone, asOf), page, size);
    }
}
