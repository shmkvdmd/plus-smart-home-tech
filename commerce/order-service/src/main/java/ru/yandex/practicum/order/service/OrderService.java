package ru.yandex.practicum.order.service;

import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.order.client.InventoryClient;
import ru.yandex.practicum.order.client.ProductClient;
import ru.yandex.practicum.order.client.dto.InventoryReserveRequest;
import ru.yandex.practicum.order.client.dto.InventoryReserveResponse;
import ru.yandex.practicum.order.client.dto.ProductResponse;
import ru.yandex.practicum.order.dto.CreateOrderRequest;
import ru.yandex.practicum.order.dto.OrderDto;
import ru.yandex.practicum.order.dto.OrderItemDto;
import ru.yandex.practicum.order.dto.OrderItemRequest;
import ru.yandex.practicum.order.entity.CustomerOrder;
import ru.yandex.practicum.order.entity.OrderItem;
import ru.yandex.practicum.order.exception.InventoryServiceUnavailableException;
import ru.yandex.practicum.order.exception.NotFoundException;
import ru.yandex.practicum.order.exception.OrderProcessingException;
import ru.yandex.practicum.order.exception.ProductServiceUnavailableException;
import ru.yandex.practicum.order.repository.OrderRepository;
import ru.yandex.practicum.order.service.result.ServiceCallResult;
import ru.yandex.practicum.order.service.result.ServiceCallResult.Degraded;
import ru.yandex.practicum.order.service.result.ServiceCallResult.Failure;
import ru.yandex.practicum.order.service.result.ServiceCallResult.Success;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class OrderService {

    private static final String STATUS_CONFIRMED = "CONFIRMED";
    private static final String STATUS_PENDING_CONFIRMATION = "PENDING_CONFIRMATION";

    private final OrderRepository repository;
    private final ProductClient productClient;
    private final InventoryClient inventoryClient;

    public OrderDto create(CreateOrderRequest request) {
        ProductsSnapshot catalog = loadProducts(request.items());
        Map<Long, Integer> totalQuantities = totalQuantities(request.items());

        List<InventoryReserveRequest> reserved = new ArrayList<>();
        try {
            boolean inventoryDegraded = reserveAll(totalQuantities, reserved);
            CustomerOrder order = buildOrder(request, catalog.products());
            applyStatus(order, catalog.degraded(), inventoryDegraded);
            return toDto(repository.save(order));
        } catch (RuntimeException e) {
            releaseAll(reserved);
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public OrderDto findById(Long id) {
        return toDto(repository.findWithItemsById(id)
                .orElseThrow(() -> new NotFoundException("Заказ не найден")));
    }

    @Transactional(readOnly = true)
    public List<OrderDto> findAll() {
        return repository.findAll().stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderDto> findByEmail(String email) {
        return repository.findByCustomerEmailIgnoreCaseOrderByCreatedAtDesc(email).stream().map(this::toDto).toList();
    }

    private ProductsSnapshot loadProducts(List<OrderItemRequest> items) {
        Map<Long, ProductResponse> products = new LinkedHashMap<>();
        boolean degraded = false;
        for (Long productId : items.stream().map(OrderItemRequest::productId).distinct().toList()) {
            switch (fetchActiveProduct(productId)) {
                case Success<ProductResponse> success -> products.put(productId, success.data());
                case Failure<ProductResponse> failure ->
                        throw new OrderProcessingException(failure.message(), failure.cause());
                case Degraded<ProductResponse> ignored -> degraded = true;
            }
        }
        return new ProductsSnapshot(products, degraded);
    }

    private ServiceCallResult<ProductResponse> fetchActiveProduct(Long productId) {
        ProductResponse product;
        try {
            product = productClient.getById(productId);
        } catch (ProductServiceUnavailableException e) {
            return new Degraded<>(e);
        } catch (FeignException.NotFound e) {
            return new Failure<>("Товар не найден: productId=" + productId, e);
        } catch (FeignException e) {
            log.error("Ошибка product-service при получении товара {}: status={}", productId, e.status(), e);
            return new Failure<>("Не удалось получить данные товара productId=" + productId, e);
        }
        if (product == null) {
            return new Failure<>("Товар не найден: productId=" + productId, null);
        }
        if (!Boolean.TRUE.equals(product.active())) {
            return new Failure<>("Товар снят с продажи: productId=" + productId, null);
        }
        return new Success<>(product);
    }

    private Map<Long, Integer> totalQuantities(List<OrderItemRequest> items) {
        Map<Long, Integer> totals = new LinkedHashMap<>();
        for (OrderItemRequest item : items) {
            totals.merge(item.productId(), item.quantity(), Integer::sum);
        }
        return totals;
    }

    private boolean reserveAll(Map<Long, Integer> totalQuantities, List<InventoryReserveRequest> reserved) {
        boolean degraded = false;
        for (Map.Entry<Long, Integer> entry : totalQuantities.entrySet()) {
            InventoryReserveRequest request = new InventoryReserveRequest(entry.getKey(), entry.getValue());
            switch (reserve(request)) {
                case Success<InventoryReserveResponse> ignored -> reserved.add(request);
                case Failure<InventoryReserveResponse> failure ->
                        throw new OrderProcessingException(failure.message(), failure.cause());
                case Degraded<InventoryReserveResponse> ignored -> degraded = true;
            }
        }
        return degraded;
    }

    private ServiceCallResult<InventoryReserveResponse> reserve(InventoryReserveRequest request) {
        Long productId = request.productId();
        InventoryReserveResponse response;
        try {
            response = inventoryClient.reserve(request);
        } catch (InventoryServiceUnavailableException e) {
            return new Degraded<>(e);
        } catch (FeignException.NotFound e) {
            return new Failure<>("Складская запись не найдена для товара productId=" + productId, e);
        } catch (FeignException.Conflict e) {
            return new Failure<>("Недостаточно товара на складе: productId=" + productId, e);
        } catch (FeignException e) {
            log.error("Ошибка inventory-service при резервировании {}: status={}", request, e.status(), e);
            return new Failure<>("Не удалось зарезервировать товар productId=" + productId, e);
        }
        if (response == null || !response.success()) {
            return new Failure<>("Недостаточно товара на складе: productId=" + productId, null);
        }
        return new Success<>(response);
    }

    private void applyStatus(CustomerOrder order, boolean catalogDegraded, boolean inventoryDegraded) {
        if (!catalogDegraded && !inventoryDegraded) {
            order.setStatus(STATUS_CONFIRMED);
            order.setStatusDetails("Заказ подтверждён, товары зарезервированы");
            return;
        }
        List<String> reasons = new ArrayList<>();
        if (catalogDegraded) {
            reasons.add("нет данных каталога");
        }
        if (inventoryDegraded) {
            reasons.add("резерв не подтверждён");
        }
        order.setStatus(STATUS_PENDING_CONFIRMATION);
        order.setStatusDetails("Заказ требует ручной проверки: " + String.join(", ", reasons));
    }

    private CustomerOrder buildOrder(CreateOrderRequest request, Map<Long, ProductResponse> products) {
        CustomerOrder order = new CustomerOrder();
        order.setCustomerName(request.customerName());
        order.setCustomerEmail(request.customerEmail());
        order.setCreatedAt(LocalDateTime.now());

        BigDecimal total = BigDecimal.ZERO;
        for (OrderItemRequest itemRequest : request.items()) {
            ProductResponse product = products.get(itemRequest.productId());
            OrderItem item = new OrderItem();
            item.setOrder(order);
            item.setProductId(itemRequest.productId());
            item.setQuantity(itemRequest.quantity());
            if (product == null) {
                item.setProductName("Товар #" + itemRequest.productId() + " (ожидает проверки)");
                item.setPrice(BigDecimal.ZERO);
            } else {
                item.setProductName(product.name());
                item.setPrice(product.price());
            }
            order.getItems().add(item);
            total = total.add(item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
        }
        order.setTotalPrice(total);
        return order;
    }

    private void releaseAll(List<InventoryReserveRequest> reserved) {
        for (int i = reserved.size() - 1; i >= 0; i--) {
            InventoryReserveRequest request = reserved.get(i);
            try {
                inventoryClient.release(request);
                log.info("Резерв снят: {}", request);
            } catch (Exception e) {
                log.error("Не удалось снять резерв {} — требуется ручная проверка склада", request, e);
            }
        }
    }

    private OrderDto toDto(CustomerOrder order) {
        List<OrderItemDto> items = order.getItems().stream()
                .map(item -> new OrderItemDto(item.getId(), item.getProductId(), item.getProductName(), item.getQuantity(), item.getPrice()))
                .toList();
        return new OrderDto(order.getId(), order.getCustomerName(), order.getCustomerEmail(), order.getStatus(),
                order.getTotalPrice(), order.getStatusDetails(), order.getCreatedAt(), items);
    }

    private record ProductsSnapshot(Map<Long, ProductResponse> products, boolean degraded) {
    }
}
