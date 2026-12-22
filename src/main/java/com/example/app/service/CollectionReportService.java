package com.example.app.service;

import com.example.app.dto.response.DailyCollectionResponse;
import com.example.app.dto.response.ItemCollectionResponse;
import com.example.app.exception.NotFoundException;
import com.example.app.repository.OrderRepository;
import com.example.app.repository.TempleRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CollectionReportService {

    private final TempleRepository templeRepository;
    private final OrderRepository orderRepository;
    private final Clock clock;

    public CollectionReportService(TempleRepository templeRepository, OrderRepository orderRepository, Clock clock) {
        this.templeRepository = templeRepository;
        this.orderRepository = orderRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public DailyCollectionResponse daily(Long templeId, LocalDate date) {
        if (!templeRepository.existsById(templeId)) {
            throw new NotFoundException("Temple %d not found".formatted(templeId));
        }
        ZoneId zone = clock.getZone();
        Instant from = date.atStartOfDay(zone).toInstant();
        Instant to = date.plusDays(1).atStartOfDay(zone).toInstant();
        List<ItemCollectionResponse> items = orderRepository.collectionByItem(templeId, from, to);
        BigDecimal total = items.stream()
                .map(ItemCollectionResponse::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        return new DailyCollectionResponse(templeId, date, zone.getId(), total, items);
    }
}
