package ru.yandex.practicum.product.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.product.dto.CreateProductRequest;
import ru.yandex.practicum.product.dto.ProductDto;
import ru.yandex.practicum.product.dto.UpdateProductRequest;
import ru.yandex.practicum.product.entity.Product;
import ru.yandex.practicum.product.exception.NotFoundException;
import ru.yandex.practicum.product.mapper.ProductMapper;
import ru.yandex.practicum.product.repository.ProductRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryService categoryService;
    private final ProductMapper productMapper;

    public List<ProductDto> findActive() {
        return productRepository.findByActiveTrueOrderByIdAsc().stream()
                .map(productMapper::toDto)
                .toList();
    }

    public ProductDto findById(Long id) {
        return productMapper.toDto(getProduct(id));
    }

    public List<ProductDto> findByCategory(Long categoryId) {
        categoryService.getCategory(categoryId);
        return productRepository.findByCategoryIdAndActiveTrueOrderByIdAsc(categoryId).stream()
                .map(productMapper::toDto)
                .toList();
    }

    public List<ProductDto> search(String query) {
        return productRepository.findByActiveTrueAndNameContainingIgnoreCaseOrderByIdAsc(query).stream()
                .map(productMapper::toDto)
                .toList();
    }

    @Transactional
    public ProductDto create(CreateProductRequest request) {
        Product product = new Product();
        product.setName(request.name());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setImageUrl(request.imageUrl());
        product.setActive(true);
        if (request.categoryId() != null) {
            product.setCategory(categoryService.getCategory(request.categoryId()));
        }
        return productMapper.toDto(productRepository.save(product));
    }

    @Transactional
    public ProductDto update(Long id, UpdateProductRequest request) {
        Product product = getProduct(id);
        if (request.name() != null) {
            product.setName(request.name());
        }
        if (request.description() != null) {
            product.setDescription(request.description());
        }
        if (request.price() != null) {
            product.setPrice(request.price());
        }
        if (request.imageUrl() != null) {
            product.setImageUrl(request.imageUrl());
        }
        if (request.active() != null) {
            product.setActive(request.active());
        }
        if (request.categoryId() != null) {
            product.setCategory(categoryService.getCategory(request.categoryId()));
        }
        return productMapper.toDto(productRepository.save(product));
    }

    private Product getProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Товар не найден"));
    }
}
