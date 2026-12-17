package ru.yandex.practicum.order.controller;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.yandex.practicum.order.dto.CreateOrderRequest;
import ru.yandex.practicum.order.dto.OrderDto;
import ru.yandex.practicum.order.service.OrderService;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService orderService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDto create(@Valid @RequestBody CreateOrderRequest request) { return orderService.create(request); }

    @GetMapping("/{id}")
    public OrderDto getById(@PathVariable Long id) { return orderService.findById(id); }

    @GetMapping
    public List<OrderDto> getAll() { return orderService.findAll(); }

    @GetMapping("/by-email")
    public List<OrderDto> getByEmail(@RequestParam String email) { return orderService.findByEmail(email); }
}
