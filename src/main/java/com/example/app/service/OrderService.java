package com.example.app.service;

import com.example.app.dto.request.CreateOrderRequest;
import com.example.app.dto.request.OrderLineRequest;
import com.example.app.dto.response.OrderResponse;
import com.example.app.entity.PrasadamItem;
import com.example.app.entity.PrasadamOrder;
import com.example.app.entity.Temple;
import com.example.app.exception.BadRequestException;
import com.example.app.exception.ConflictException;
import com.example.app.exception.NotFoundException;
import com.example.app.mapper.OrderMapper;
import com.example.app.repository.OrderRepository;
import com.example.app.repository.PrasadamItemRepository;
import com.example.app.repository.TempleRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final TempleRepository templeRepository;
    private final PrasadamItemRepository itemRepository;
    private final OrderRepository orderRepository;
    private final OrderMapper orderMapper;
    private final Clock clock;

    public OrderService(
            TempleRepository templeRepository,
            PrasadamItemRepository itemRepository,
            OrderRepository orderRepository,
            OrderMapper orderMapper,
            Clock clock) {
        this.templeRepository = templeRepository;
        this.itemRepository = itemRepository;
        this.orderRepository = orderRepository;
        this.orderMapper = orderMapper;
        this.clock = clock;
    }

    @Transactional
    public OrderResponse place(CreateOrderRequest request) {
        if (request.collectionDate().isBefore(LocalDate.now(clock))) {
            throw new BadRequestException("Collection date must be today or later");
        }
        Temple temple = templeRepository.findById(request.templeId())
                .orElseThrow(() -> new NotFoundException("Temple %d not found".formatted(request.templeId())));

        Map<Long, Integer> quantityByItemId = request.items().stream()
                .collect(Collectors.toMap(
                        OrderLineRequest::itemId, OrderLineRequest::quantity, Integer::sum, TreeMap::new));
        Map<Long, PrasadamItem> itemsById = itemRepository.findAllByIdForUpdate(quantityByItemId.keySet()).stream()
                .collect(Collectors.toMap(PrasadamItem::getId, Function.identity()));

        PrasadamOrder order = new PrasadamOrder(
                temple,
                request.devoteeName(),
                request.phone(),
                request.counter(),
                request.collectionDate(),
                Instant.now(clock));
        quantityByItemId.forEach((itemId, quantity) -> {
            PrasadamItem item = orderableItem(itemsById.get(itemId), itemId, temple);
            checkDailyLimit(item, request.collectionDate(), quantity);
            order.addLine(item, quantity);
        });

        return orderMapper.toResponse(orderRepository.save(order));
    }

    @Transactional(readOnly = true)
    public OrderResponse get(Long id) {
        return orderRepository.findById(id)
                .map(orderMapper::toResponse)
                .orElseThrow(() -> new NotFoundException("Order %d not found".formatted(id)));
    }

    private void checkDailyLimit(PrasadamItem item, LocalDate collectionDate, int quantity) {
        if (!item.hasDailyLimit()) {
            return;
        }
        long alreadyOrdered = orderRepository.orderedQuantity(item.getTemple().getId(), collectionDate, item.getId());
        if (item.exceedsDailyLimit(alreadyOrdered, quantity)) {
            long left = Math.max(0, item.getDailyLimit() - alreadyOrdered);
            throw new ConflictException("Daily limit reached for '%s' on %s: %d of %d left"
                    .formatted(item.getName(), collectionDate, left, item.getDailyLimit()));
        }
    }

    @Transactional
    public OrderResponse cancel(Long id) {
        PrasadamOrder order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new NotFoundException("Order %d not found".formatted(id)));
        if (order.isCancelled()) {
            throw new ConflictException("Order %d is already cancelled".formatted(id));
        }
        order.cancel(Instant.now(clock));
        return orderMapper.toResponse(order);
    }

    private PrasadamItem orderableItem(PrasadamItem item, Long itemId, Temple temple) {
        if (item == null || !item.belongsTo(temple)) {
            throw new NotFoundException("Item %d not found in temple %d".formatted(itemId, temple.getId()));
        }
        if (!item.isActive()) {
            throw new ConflictException("Item '%s' is not active".formatted(item.getName()));
        }
        return item;
    }
}
