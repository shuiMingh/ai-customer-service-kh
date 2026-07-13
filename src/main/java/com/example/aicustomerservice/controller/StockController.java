package com.example.aicustomerservice.controller;

import com.example.aicustomerservice.dto.ApiResponse;
import com.example.aicustomerservice.dto.StockSummaryDTO;
import com.example.aicustomerservice.dto.StockToolRequest;
import com.example.aicustomerservice.dto.StockToolResult;
import com.example.aicustomerservice.service.StockTool;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stock")
public class StockController {

    private final StockTool stockTool;

    public StockController(StockTool stockTool) {
        this.stockTool = stockTool;
    }

    @GetMapping("/query")
    public ApiResponse<StockSummaryDTO> queryStock(
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) String keyword
    ) {
        StockToolResult result = stockTool.execute(new StockToolRequest(productId, keyword));
        if (!result.success()) {
            return ApiResponse.failure(result.message());
        }
        return ApiResponse.success((StockSummaryDTO) result.data());
    }
}
