package com.growmighty.lectures.firstday.product.presentation;

import com.growmighty.lectures.firstday.common.response.ApiResponse;
import com.growmighty.lectures.firstday.product.application.ProductSearchService;
import com.growmighty.lectures.firstday.product.application.ProductSearchSyncService;
import com.growmighty.lectures.firstday.product.presentation.dto.ProductSearchResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/products/search")
public class ProductSearchController {

    private final ProductSearchService searchService;
    private final ProductSearchSyncService syncService;

    @GetMapping
    public ApiResponse<List<ProductSearchResponse>> search(
        @RequestParam String keyword,
        @RequestParam(required = false) Double minPrice,
        @RequestParam(required = false) Double maxPrice,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "10") int size) {
        // 기존 JSON 필드와 검색 순서를 유지하면서 색인 문서를 API 응답 형식으로 변환한다.
        List<ProductSearchResponse> responses = searchService.search(keyword, minPrice, maxPrice, page, size)
            .stream()
            .map(document -> new ProductSearchResponse(
                document.getId(),
                document.getSellerId(),
                document.getName(),
                document.getDescription(),
                document.getPrice(),
                document.getStatus(),
                document.getSalesCount()))
            .toList();
        return ApiResponse.ok(responses);
    }

    @GetMapping("/autocomplete")
    public ApiResponse<List<String>> autocomplete(@RequestParam String prefix) {
        return ApiResponse.ok(searchService.autocomplete(prefix));
    }

    @PostMapping("/internal/reindex")
    public ApiResponse<Long> reindex() {
        return ApiResponse.ok(syncService.reindexAll());
    }

    @PostMapping("/perf-demo")
    public void perfDemo() {
        syncService.perfDemo();
    }
}
