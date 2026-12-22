package com.example.app.controller;

import com.example.app.dto.request.ItemRequest;
import com.example.app.dto.response.ItemResponse;
import com.example.app.service.PrasadamItemService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
@Tag(name = "Prasadam items")
public class PrasadamItemController {

    private final PrasadamItemService itemService;

    public PrasadamItemController(PrasadamItemService itemService) {
        this.itemService = itemService;
    }

    @PostMapping("/temples/{templeId}/items")
    @ResponseStatus(HttpStatus.CREATED)
    public ItemResponse create(@PathVariable Long templeId, @Valid @RequestBody ItemRequest request) {
        return itemService.create(templeId, request);
    }

    @GetMapping("/temples/{templeId}/items")
    public List<ItemResponse> list(@PathVariable Long templeId) {
        return itemService.list(templeId);
    }

    @PutMapping("/items/{id}")
    public ItemResponse update(@PathVariable Long id, @Valid @RequestBody ItemRequest request) {
        return itemService.update(id, request);
    }
}
