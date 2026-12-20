package ru.yandex.practicum.inventory.service;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.inventory.dto.*;
import ru.yandex.practicum.inventory.entity.InventoryItem;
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
        InventoryItem inventoryItem = new InventoryItem();
        inventoryItem.setProductId(request.productId());
        inventoryItem.setQuantity(request.quantity());
        return toDto(repository.save(inventoryItem));
    }

    @Transactional
    public InventoryDto update(UpdateInventoryRequest request) {
        InventoryItem inventoryItem = getInventory(request.productId());
        if (request.quantity() < inventoryItem.getReservedQuantity()) {
            throw new IllegalArgumentException("Количество не может быть меньше зарезервированного остатка");
        }
        inventoryItem.setQuantity(request.quantity());
        return toDto(repository.save(inventoryItem));
    }

    @Transactional
    public ReserveResponse reserve(ReserveRequest request) {
        InventoryItem inventoryItem = getInventory(request.productId());
        int available = inventoryItem.getQuantity() - inventoryItem.getReservedQuantity();
        if (available < request.quantity()) {
            throw new InsufficientStockException("Недостаточно товара на складе");
        }
        inventoryItem.setReservedQuantity(inventoryItem.getReservedQuantity() + request.quantity());
        repository.save(inventoryItem);
        return new ReserveResponse(true, inventoryItem.getQuantity() - inventoryItem.getReservedQuantity(), "Товар зарезервирован");
    }

    @Transactional
    public ReserveResponse release(ReserveRequest request) {
        InventoryItem inventoryItem = getInventory(request.productId());
        if (inventoryItem.getReservedQuantity() < request.quantity()) {
            throw new IllegalArgumentException(String.format(
                    "Нельзя снять резерв productId=%d: запрошено %d, зарезервировано %d",
                    request.productId(), request.quantity(), inventoryItem.getReservedQuantity()));
        }
        inventoryItem.setReservedQuantity(inventoryItem.getReservedQuantity() - request.quantity());
        repository.save(inventoryItem);
        return new ReserveResponse(true, inventoryItem.getQuantity() - inventoryItem.getReservedQuantity(), "Резерв снят");
    }

    private InventoryItem getInventory(Long productId) {
        return repository.findByProductId(productId)
                .orElseThrow(() -> new NotFoundException("Складская запись не найдена"));
    }

    private InventoryDto toDto(InventoryItem inventoryItem) {
        return new InventoryDto(inventoryItem.getId(), inventoryItem.getProductId(), inventoryItem.getQuantity(),
                inventoryItem.getReservedQuantity(), inventoryItem.getQuantity() - inventoryItem.getReservedQuantity());
    }
}
