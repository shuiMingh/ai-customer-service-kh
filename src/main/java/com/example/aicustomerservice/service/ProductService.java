package com.example.aicustomerservice.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.aicustomerservice.dto.ProductDetailDTO;
import com.example.aicustomerservice.dto.ProductListItemDTO;
import com.example.aicustomerservice.dto.ProductSearchRequest;
import com.example.aicustomerservice.entity.Product;

import java.util.List;
import java.util.Optional;

public interface ProductService extends IService<Product> {

    List<ProductListItemDTO> listProducts();

    Optional<ProductDetailDTO> getProductDetail(Long id);

    List<ProductListItemDTO> searchProducts(ProductSearchRequest request);

    Optional<Product> getProductEntity(Long id);

    Optional<Product> findProductByKeyword(String keyword);

    boolean decreaseStock(Long productId, int quantity);

    void increaseStock(Long productId, int quantity);
}
