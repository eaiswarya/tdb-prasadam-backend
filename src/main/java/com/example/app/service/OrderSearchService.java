package com.example.app.service;

import com.example.app.dto.request.OrderSearchCriteria;
import com.example.app.dto.response.OrderSummaryResponse;
import com.example.app.dto.response.PageResponse;
import com.example.app.exception.NotFoundException;
import com.example.app.mapper.OrderMapper;
import com.example.app.repository.OrderRepository;
import com.example.app.repository.OrderSpecifications;
import com.example.app.repository.TempleRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderSearchService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("placedAt"), Sort.Order.desc("id"));

    private final TempleRepository templeRepository;
    private final OrderRepository orderRepository;
    private final OrderMapper orderMapper;

    public OrderSearchService(
            TempleRepository templeRepository, OrderRepository orderRepository, OrderMapper orderMapper) {
        this.templeRepository = templeRepository;
        this.orderRepository = orderRepository;
        this.orderMapper = orderMapper;
    }

    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> search(Long templeId, OrderSearchCriteria criteria, int page, int size) {
        if (!templeRepository.existsById(templeId)) {
            throw new NotFoundException("Temple %d not found".formatted(templeId));
        }
        long asOf = criteria.asOf() != null ? criteria.asOf() : orderRepository.findMaxId();
        OrderSearchCriteria snapshot = new OrderSearchCriteria(
                criteria.collectionDate(), criteria.status(), criteria.phone(), asOf);
        PageRequest pageRequest = PageRequest.of(page - 1, size, NEWEST_FIRST);
        return PageResponse.of(orderRepository
                .findAll(OrderSpecifications.matching(templeId, snapshot), pageRequest)
                .map(orderMapper::toSummary), asOf);
    }
}
