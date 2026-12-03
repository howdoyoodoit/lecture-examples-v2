package com.growmighty.lectures.firstday.product.application;

import com.growmighty.lectures.firstday.product.domain.ProductRepository;
import com.growmighty.lectures.firstday.product.infrastructure.search.ProductDocument;
import com.growmighty.lectures.firstday.product.infrastructure.search.ProductElasticSearchRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductSearchSyncService {

    private final ProductRepository productRepository;
    private final ProductElasticSearchRepository elasticSearchRepository;

    @Transactional(readOnly = true)
    public long reindexAll() {
        List<ProductDocument> docs = productRepository.findAll().stream()
            .map(ProductDocument::from)
            .toList();
        elasticSearchRepository.saveAll(docs);        // ★ 내부적으로 bulk API 사용 — Step 7에서 단건 저장과 비교
        log.info("전체 재색인 완료: {}건", docs.size());
        return docs.size();
    }

    public void perfDemo() {
        List<ProductDocument> docs = new java.util.ArrayList<>();
        for (long i = 100_000; i < 105_000; i++) {
            docs.add(new ProductDocument(i, 1L, "부하테스트 상품 " + i, "desc",
                java.math.BigDecimal.valueOf(1000), "ON_SALE", 0));
        }
        long t1 = System.currentTimeMillis();
        docs.subList(0, 500).forEach(elasticSearchRepository::save);              // 단건 × 500
        long t2 = System.currentTimeMillis();
        elasticSearchRepository.saveAll(docs.subList(500, 5000));                 // bulk 4,500건
        long t3 = System.currentTimeMillis();
        log.info("단건 500건: {}ms  |  bulk 4500건: {}ms", t2 - t1, t3 - t2);
    }
}
