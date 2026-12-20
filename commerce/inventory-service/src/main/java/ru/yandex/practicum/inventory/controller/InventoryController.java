package ru.yandex.practicum.inventory.controller;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.yandex.practicum.inventory.dto.*;
import ru.yandex.practicum.inventory.service.InventoryService;

@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
public class InventoryController {
    private final InventoryService inventoryService;

    @GetMapping
    public List<InventoryDto> getAll() { return inventoryService.findAll(); }

    @GetMapping("/{productId}")
    public InventoryDto getByProductId(@PathVariable Long productId) { return inventoryService.findByProductId(productId); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public InventoryDto create(@Valid @RequestBody UpdateInventoryRequest request) { return inventoryService.create(request); }

    @PutMapping
    public InventoryDto update(@Valid @RequestBody UpdateInventoryRequest request) { return inventoryService.update(request); }

    @PostMapping("/reserve")
    public ReserveResponse reserve(@Valid @RequestBody ReserveRequest request) { return inventoryService.reserve(request); }

    @PostMapping("/release")
    public ReserveResponse release(@Valid @RequestBody ReserveRequest request) { return inventoryService.release(request); }
}
