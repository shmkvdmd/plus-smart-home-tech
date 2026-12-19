package ru.yandex.practicum.order.repository;

import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.yandex.practicum.order.entity.CustomerOrder;

public interface OrderRepository extends JpaRepository<CustomerOrder, Long> {
    @Override @EntityGraph(attributePaths = "items")
    List<CustomerOrder> findAll();
    @EntityGraph(attributePaths = "items")
    List<CustomerOrder> findByCustomerEmailIgnoreCaseOrderByCreatedAtDesc(String customerEmail);
    @EntityGraph(attributePaths = "items")
    java.util.Optional<CustomerOrder> findWithItemsById(Long id);
}
