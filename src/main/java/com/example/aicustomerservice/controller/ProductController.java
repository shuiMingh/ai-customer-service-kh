package com.example.aicustomerservice.controller;

import com.example.aicustomerservice.dto.ApiResponse;
import com.example.aicustomerservice.dto.ProductDetailDTO;
import com.example.aicustomerservice.dto.ProductListItemDTO;
import com.example.aicustomerservice.dto.ProductSearchRequest;
import com.example.aicustomerservice.service.ProductService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/product")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/list")
    public ApiResponse<List<ProductListItemDTO>> listProducts() {
        return ApiResponse.success(productService.listProducts());
    }

    @GetMapping("/search")
    public ApiResponse<List<ProductListItemDTO>> searchProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) String scene
    ) {
        return ApiResponse.success(
                productService.searchProducts(new ProductSearchRequest(keyword, category, maxPrice, scene))
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ProductDetailDTO>> getProductDetail(@PathVariable Long id) {
        Optional<ProductDetailDTO> productDetail = productService.getProductDetail(id);
        if (productDetail.isEmpty()) {
            return ResponseEntity.status(404)
                    .body(ApiResponse.failure("Product not found, id=" + id));
        }

        return ResponseEntity.ok(ApiResponse.success(productDetail.get()));
    }
}
