package com.example.aicustomerservice.service;

import com.example.aicustomerservice.dto.StockSummaryDTO;
import com.example.aicustomerservice.dto.StockToolRequest;
import com.example.aicustomerservice.dto.StockToolResult;
import com.example.aicustomerservice.entity.Product;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class StockTool {

    private final ProductService productService;

    public StockTool(ProductService productService) {
        this.productService = productService;
    }

    public StockToolResult execute(StockToolRequest request) {
        Optional<Product> product = resolveProduct(request);
        if (product.isEmpty()) {
            return new StockToolResult("stockTool", "queryStock", false, null, "没有找到对应商品库存");
        }

        Product value = product.get();
        return new StockToolResult(
                "stockTool",
                "queryStock",
                true,
                new StockSummaryDTO(value.getId(), value.getName(), value.getPrice(), value.getStock()),
                "库存查询成功"
        );
    }

    private Optional<Product> resolveProduct(StockToolRequest request) {
        if (request == null) {
            return Optional.empty();
        }
        if (request.productId() != null) {
            return productService.getProductEntity(request.productId());
        }
        return productService.findProductByKeyword(request.productKeyword());
    }
}
