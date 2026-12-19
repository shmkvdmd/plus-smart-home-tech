package ru.yandex.practicum.order.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.order.dto.*;
import ru.yandex.practicum.order.entity.*;
import ru.yandex.practicum.order.exception.NotFoundException;
import ru.yandex.practicum.order.repository.OrderRepository;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderService {
    private final OrderRepository repository;

    @Transactional
    public OrderDto create(CreateOrderRequest request) {
        CustomerOrder order = new CustomerOrder();
        order.setCustomerName(request.customerName());
        order.setCustomerEmail(request.customerEmail());
        order.setStatus("CREATED");
        order.setCreatedAt(LocalDateTime.now());
        order.setStatusDetails(null);
        BigDecimal total = BigDecimal.ZERO;
        for (OrderItemRequest requestedItem : request.items()) {
            OrderItem item = new OrderItem();
            item.setOrder(order);
            item.setProductId(requestedItem.productId());
            item.setProductName(requestedItem.productName());
            item.setQuantity(requestedItem.quantity());
            item.setPrice(requestedItem.price());
            order.getItems().add(item);
            total = total.add(requestedItem.price().multiply(BigDecimal.valueOf(requestedItem.quantity())));
        }
        order.setTotalPrice(total);
        return toDto(repository.save(order));
    }

    public OrderDto findById(Long id) {
        return toDto(repository.findWithItemsById(id)
                .orElseThrow(() -> new NotFoundException("Заказ не найден")));
    }

    public List<OrderDto> findAll() { return repository.findAll().stream().map(this::toDto).toList(); }

    public List<OrderDto> findByEmail(String email) {
        return repository.findByCustomerEmailIgnoreCaseOrderByCreatedAtDesc(email).stream().map(this::toDto).toList();
    }

    private OrderDto toDto(CustomerOrder order) {
        List<OrderItemDto> items = order.getItems().stream()
                .map(item -> new OrderItemDto(item.getId(), item.getProductId(), item.getProductName(), item.getQuantity(), item.getPrice()))
                .toList();
        return new OrderDto(order.getId(), order.getCustomerName(), order.getCustomerEmail(), order.getStatus(),
                order.getTotalPrice(), order.getStatusDetails(), order.getCreatedAt(), items);
    }
}
