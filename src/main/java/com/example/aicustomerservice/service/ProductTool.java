package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.ProductDetailDTO;
import com.example.aicustomerservice.dto.ProductListItemDTO;
import com.example.aicustomerservice.dto.ProductSearchRequest;
import com.example.aicustomerservice.dto.ProductToolRequest;
import com.example.aicustomerservice.dto.ProductToolResult;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Service
public class ProductTool {

    private final ProductService productService;

    public ProductTool(ProductService productService) {
        this.productService = productService;
    }

    public ProductToolResult execute(ProductToolRequest request) {
        if (request == null || request.action() == null || request.action().isBlank()) {
            return new ProductToolResult(
                    "productTool",
                    "unknown",
                    false,
                    null,
                    "Missing valid product tool action"
            );
        }

        return switch (request.action().trim()) {
            case "listProducts" -> listProducts();
            case "getProductDetail" -> getProductDetail(request.productId());
            case "searchProducts" -> searchProducts(
                    request.keyword(),
                    request.category(),
                    request.maxPrice(),
                    request.scene()
            );
            default -> new ProductToolResult(
                    "productTool",
                    request.action(),
                    false,
                    null,
                    "Unsupported product tool action: " + request.action()
            );
        };
    }

    public String toolSchemaDescription() {
        return """
                Tool name: productTool
                Available actions:
                1. listProducts
                   description: Query product list when the user wants to browse products.
                   input schema: {"action":"listProducts"}
                2. getProductDetail
                   description: Query a single product detail by product id.
                   input schema: {"action":"getProductDetail","productId":1}
                3. searchProducts
                   description: Query products by keyword, category, price ceiling, or usage scene.
                   input schema: {"action":"searchProducts","keyword":"机械键盘","category":"电脑外设","maxPrice":500,"scene":"游戏"}
                """;
    }

    private ProductToolResult listProducts() {
        List<ProductListItemDTO> products = productService.listProducts();
        return new ProductToolResult(
                "productTool",
                "listProducts",
                true,
                products,
                "Found " + products.size() + " products"
        );
    }

    private ProductToolResult getProductDetail(Long productId) {
        if (productId == null) {
            return new ProductToolResult(
                    "productTool",
                    "getProductDetail",
                    false,
                    null,
                    "productId must not be null when querying product detail"
            );
        }

        Optional<ProductDetailDTO> product = productService.getProductDetail(productId);
        if (product.isEmpty()) {
            return new ProductToolResult(
                    "productTool",
                    "getProductDetail",
                    false,
                    null,
                    "Product not found, id=" + productId
            );
        }

        return new ProductToolResult(
                "productTool",
                "getProductDetail",
                true,
                product.get(),
                "Product detail found"
        );
    }

    private ProductToolResult searchProducts(String keyword, String category, BigDecimal maxPrice, String scene) {
        List<ProductListItemDTO> products = productService.searchProducts(
                new ProductSearchRequest(keyword, category, maxPrice, scene)
        );
        return new ProductToolResult(
                "productTool",
                "searchProducts",
                true,
                products,
                "Found " + products.size() + " matched products"
        );
    }
}
