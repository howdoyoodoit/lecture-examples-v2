package com.growmighty.lectures.firstday.product.domain;

import java.util.List;
import java.util.Optional;

public interface ProductRepository {
    Product save(Product product);

    Optional<Product> findById(Long id);

    // 작성자 Codex | 2026-12-02 23:38 KST
    // 조회한 상품을 DB에서 삭제할 수 있도록 저장소 계약에 정의한다.
    void delete(Product product);

    List<Product> findAll();      // ★ 추가 — 재색인용
}
