package com.example.aicustomerservice.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.aicustomerservice.dto.ProductDetailDTO;
import com.example.aicustomerservice.dto.ProductListItemDTO;
import com.example.aicustomerservice.dto.ProductSearchRequest;
import com.example.aicustomerservice.entity.Product;
import com.example.aicustomerservice.mapper.ProductMapper;
import com.example.aicustomerservice.service.ProductService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
public class ProductServiceImpl extends ServiceImpl<ProductMapper, Product> implements ProductService {

    private final ProductMapper productMapper;

    public ProductServiceImpl(ProductMapper productMapper) {
        this.productMapper = productMapper;
    }

    @Override
    public List<ProductListItemDTO> listProducts() {
        LambdaQueryWrapper<Product> queryWrapper = new LambdaQueryWrapper<Product>()
                .select(Product::getId, Product::getName, Product::getPrice, Product::getStock)
                .orderByDesc(Product::getCreateTime);

        return productMapper.selectList(queryWrapper).stream()
                .map(product -> new ProductListItemDTO(
                        product.getId(),
                        product.getName(),
                        product.getPrice(),
                        product.getStock()
                ))
                .toList();
    }

    @Override
    public Optional<ProductDetailDTO> getProductDetail(Long id) {
        Product product = productMapper.selectById(id);
        if (product == null) {
            return Optional.empty();
        }

        return Optional.of(new ProductDetailDTO(
                product.getId(),
                product.getName(),
                product.getCategory(),
                product.getPrice(),
                product.getStock(),
                product.getDescription(),
                product.getCreateTime()
        ));
    }

    @Override
    public List<ProductListItemDTO> searchProducts(ProductSearchRequest request) {
        List<ProductListItemDTO> result = queryProducts(request, true, true);
        if (!result.isEmpty()) {
            return result;
        }

        if (request != null && request.scene() != null && !request.scene().isBlank()) {
            result = queryProducts(
                    new ProductSearchRequest(request.keyword(), request.category(), request.maxPrice(), null),
                    true,
                    false
            );
            if (!result.isEmpty()) {
                return result;
            }
        }

        if (request != null && request.keyword() != null && !request.keyword().isBlank()) {
            return queryProducts(
                    new ProductSearchRequest(request.keyword(), null, request.maxPrice(), null),
                    false,
                    false
            );
        }

        return result;
    }

    @Override
    public Optional<Product> getProductEntity(Long id) {
        return Optional.ofNullable(productMapper.selectById(id));
    }

    @Override
    public Optional<Product> findProductByKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return Optional.empty();
        }

        List<Product> products = productMapper.selectList(
                new LambdaQueryWrapper<Product>()
                        .like(Product::getName, keyword.trim())
                        .or()
                        .like(Product::getDescription, keyword.trim())
                        .orderByDesc(Product::getCreateTime)
                        .last("limit 1")
        );
        if (products.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(products.get(0));
    }

    @Override
    public boolean decreaseStock(Long productId, int quantity) {
        if (productId == null || quantity <= 0) {
            return false;
        }

        return productMapper.update(
                null,
                new LambdaUpdateWrapper<Product>()
                        .eq(Product::getId, productId)
                        .ge(Product::getStock, quantity)
                        .setSql("stock = stock - " + quantity)
        ) > 0;
    }

    @Override
    public void increaseStock(Long productId, int quantity) {
        if (productId == null || quantity <= 0) {
            return;
        }

        productMapper.update(
                null,
                new LambdaUpdateWrapper<Product>()
                        .eq(Product::getId, productId)
                        .setSql("stock = stock + " + quantity)
        );
    }

    private List<ProductListItemDTO> queryProducts(ProductSearchRequest request, boolean includeCategory, boolean includeScene) {
        LambdaQueryWrapper<Product> queryWrapper = new LambdaQueryWrapper<Product>()
                .select(Product::getId, Product::getName, Product::getPrice, Product::getStock)
                .orderByDesc(Product::getCreateTime);

        if (request != null) {
            if (request.keyword() != null && !request.keyword().isBlank()) {
                String keyword = request.keyword().trim();
                queryWrapper.and(wrapper -> wrapper
                        .like(Product::getName, keyword)
                        .or()
                        .like(Product::getDescription, keyword)
                        .or()
                        .like(Product::getCategory, keyword)
                );
            }
            if (includeCategory && request.category() != null && !request.category().isBlank()) {
                queryWrapper.like(Product::getCategory, request.category().trim());
            }
            BigDecimal maxPrice = request.maxPrice();
            if (maxPrice != null) {
                queryWrapper.le(Product::getPrice, maxPrice);
            }
            if (includeScene && request.scene() != null && !request.scene().isBlank()) {
                String scene = request.scene().trim();
                queryWrapper.and(wrapper -> wrapper
                        .like(Product::getName, scene)
                        .or()
                        .like(Product::getDescription, scene)
                        .or()
                        .like(Product::getCategory, scene)
                );
            }
        }

        return productMapper.selectList(queryWrapper).stream()
                .map(product -> new ProductListItemDTO(
                        product.getId(),
                        product.getName(),
                        product.getPrice(),
                        product.getStock()
                ))
                .toList();
    }
}
