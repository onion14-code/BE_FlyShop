package com.example.demo.service;

import com.example.demo.dto.request.ProductRequest;
import com.example.demo.dto.response.ProductResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;

public interface ProductService {

    ProductResponse create(ProductRequest request);

    ProductResponse update(Long id, ProductRequest request);

    void delete(Long id);

    ProductResponse findById(Long id);

    Page<ProductResponse> getProducts(String keyword, String category, BigDecimal minPrice, BigDecimal maxPrice, Boolean inStock, Pageable pageable);
}
