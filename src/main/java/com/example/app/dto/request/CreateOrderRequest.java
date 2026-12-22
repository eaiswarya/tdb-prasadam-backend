package com.example.app.dto.request;

import com.example.app.entity.CollectionCounter;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record CreateOrderRequest(
        @NotNull Long templeId,
        @NotBlank @Size(max = 100) String devoteeName,
        @NotNull @Pattern(regexp = "^[6-9]\\d{9}$", message = "must be a 10-digit Indian mobile number") String phone,
        @NotNull CollectionCounter counter,
        @NotNull LocalDate collectionDate,
        @NotEmpty @Size(max = 20) List<@NotNull @Valid OrderLineRequest> items) {
}
