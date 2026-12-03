package com.growmighty.lectures.firstday.product.presentation.dto;

import java.math.BigDecimal;

/**
 * 검색 API가 공개하는 필드를 정의한다. 색인 문서에 필드가 추가되어도
 * 이 응답에 선언한 필드만 클라이언트에 전달된다.
 */
public record ProductSearchResponse(
        Long id,
        Long sellerId,
        String name,
        String description,
        BigDecimal price,
        String status,
        long salesCount
) {
}
