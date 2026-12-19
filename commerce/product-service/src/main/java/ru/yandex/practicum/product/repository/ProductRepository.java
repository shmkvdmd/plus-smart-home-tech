package ru.yandex.practicum.product.repository;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.yandex.practicum.product.entity.Product;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @EntityGraph(attributePaths = "category")
    List<Product> findByActiveTrueOrderByIdAsc();

    @EntityGraph(attributePaths = "category")
    List<Product> findByCategoryIdAndActiveTrueOrderByIdAsc(Long categoryId);

    @EntityGraph(attributePaths = "category")
    List<Product> findByActiveTrueAndNameContainingIgnoreCaseOrderByIdAsc(String name);

    @Override
    @EntityGraph(attributePaths = "category")
    Optional<Product> findById(Long id);
}
