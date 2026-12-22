package com.example.app.mapper;

import com.example.app.dto.response.ItemResponse;
import com.example.app.entity.PrasadamItem;
import org.springframework.stereotype.Component;

@Component
public class ItemMapper {

    public ItemResponse toResponse(PrasadamItem item) {
        return new ItemResponse(
                item.getId(),
                item.getTemple().getId(),
                item.getName(),
                item.getPrice(),
                item.isActive(),
                item.getDailyLimit());
    }
}
