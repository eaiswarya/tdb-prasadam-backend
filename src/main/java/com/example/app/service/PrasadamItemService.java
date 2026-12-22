package com.example.app.service;

import com.example.app.dto.request.ItemRequest;
import com.example.app.dto.response.ItemResponse;
import com.example.app.entity.PrasadamItem;
import com.example.app.entity.Temple;
import com.example.app.exception.ConflictException;
import com.example.app.exception.NotFoundException;
import com.example.app.mapper.ItemMapper;
import com.example.app.repository.PrasadamItemRepository;
import com.example.app.repository.TempleRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PrasadamItemService {

    private final TempleRepository templeRepository;
    private final PrasadamItemRepository itemRepository;
    private final ItemMapper itemMapper;

    public PrasadamItemService(
            TempleRepository templeRepository, PrasadamItemRepository itemRepository, ItemMapper itemMapper) {
        this.templeRepository = templeRepository;
        this.itemRepository = itemRepository;
        this.itemMapper = itemMapper;
    }

    @Transactional
    public ItemResponse create(Long templeId, ItemRequest request) {
        Temple temple = findTemple(templeId);
        String name = request.name().strip();
        if (itemRepository.existsByTempleIdAndNameIgnoreCase(templeId, name)) {
            throw new ConflictException("Item '%s' already exists in temple %d".formatted(name, templeId));
        }
        PrasadamItem item = new PrasadamItem(temple, name, request.price(), request.active(), request.dailyLimit());
        return itemMapper.toResponse(itemRepository.save(item));
    }

    @Transactional(readOnly = true)
    public List<ItemResponse> list(Long templeId) {
        findTemple(templeId);
        return itemRepository.findByTempleIdOrderByNameAsc(templeId).stream()
                .map(itemMapper::toResponse)
                .toList();
    }

    @Transactional
    public ItemResponse update(Long itemId, ItemRequest request) {
        PrasadamItem item = itemRepository.findById(itemId)
                .orElseThrow(() -> new NotFoundException("Item %d not found".formatted(itemId)));
        Long templeId = item.getTemple().getId();
        String name = request.name().strip();
        if (itemRepository.existsByTempleIdAndNameIgnoreCaseAndIdNot(templeId, name, itemId)) {
            throw new ConflictException("Item '%s' already exists in temple %d".formatted(name, templeId));
        }
        item.update(name, request.price(), request.active(), request.dailyLimit());
        return itemMapper.toResponse(itemRepository.saveAndFlush(item));
    }

    private Temple findTemple(Long templeId) {
        return templeRepository.findById(templeId)
                .orElseThrow(() -> new NotFoundException("Temple %d not found".formatted(templeId)));
    }
}
