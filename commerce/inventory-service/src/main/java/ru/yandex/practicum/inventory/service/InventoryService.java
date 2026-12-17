package ru.yandex.practicum.inventory.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.inventory.dto.*;
import ru.yandex.practicum.inventory.entity.Inventory;
import ru.yandex.practicum.inventory.exception.*;
import ru.yandex.practicum.inventory.repository.InventoryRepository;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryService {
    private final InventoryRepository repository;

    public List<InventoryDto> findAll() {
        return repository.findAll().stream().map(this::toDto).toList();
    }

    public InventoryDto findByProductId(Long productId) {
        return toDto(getInventory(productId));
    }

    @Transactional
    public InventoryDto create(UpdateInventoryRequest request) {
        if (repository.findByProductId(request.productId()).isPresent()) {
            throw new IllegalArgumentException("Складская запись для товара уже существует");
        }
        Inventory inventory = new Inventory();
        inventory.setProductId(request.productId());
        inventory.setQuantity(request.quantity());
        return toDto(repository.save(inventory));
    }

    @Transactional
    public InventoryDto update(UpdateInventoryRequest request) {
        Inventory inventory = getInventory(request.productId());
        if (request.quantity() < inventory.getReservedQuantity()) {
            throw new IllegalArgumentException("Количество не может быть меньше зарезервированного остатка");
        }
        inventory.setQuantity(request.quantity());
        return toDto(repository.save(inventory));
    }

    @Transactional
    public ReserveResponse reserve(ReserveRequest request) {
        Inventory inventory = getInventory(request.productId());
        int available = inventory.getQuantity() - inventory.getReservedQuantity();
        if (available < request.quantity()) {
            throw new InsufficientStockException("Недостаточно товара на складе");
        }
        inventory.setReservedQuantity(inventory.getReservedQuantity() + request.quantity());
        repository.save(inventory);
        return new ReserveResponse(true, inventory.getQuantity() - inventory.getReservedQuantity(), "Товар зарезервирован");
    }

    private Inventory getInventory(Long productId) {
        return repository.findByProductId(productId)
                .orElseThrow(() -> new NotFoundException("Складская запись не найдена"));
    }

    private InventoryDto toDto(Inventory inventory) {
        return new InventoryDto(inventory.getId(), inventory.getProductId(), inventory.getQuantity(),
                inventory.getReservedQuantity(), inventory.getQuantity() - inventory.getReservedQuantity());
    }
}
