package com.growmighty.lectures.firstday.product.infrastructure.search;

import com.growmighty.lectures.firstday.product.domain.event.ProductChangedEvent;
import com.growmighty.lectures.firstday.product.domain.ProductRepository;
import com.growmighty.lectures.firstday.product.infrastructure.ai.ProductEnrichService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProductIndexer {

    private final ProductRepository productRepository;
    private final ProductSearchRepository searchRepository;
    private final ProductEnrichService enrichService;                       // ★ 추가

    @Async                                                                  // ★ 추가 — 요청 스레드에서 분리 (아래 설명)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)      // 커밋 성공 후에만 (사고 A·B 방어)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void handle(ProductChangedEvent event) {
        try {
            productRepository.findById(event.productId())                   // 이벤트엔 id만 → DB 재조회 (사고 D 방어)
                .ifPresent(product -> {
                    var enriched = enrichService.enrich(product);           // ★ 추가 — 속성 추출 + 임베딩
                    searchRepository.save(
                        ProductDocument.from(product, enriched.attributes(), enriched.embedding()));
                    log.info("AI 색인 완료 productId={}", product.getId());
                });
        } catch (Exception e) {
            // 예외 격리 = 색인 실패가 본 업무를 죽이지 않는다 (사고 A 방어) — 유실은 백필이 보정 (사고 C)
            log.error("검색 색인 실패 productId={} — 재색인 배치로 보정 필요", event.productId(), e);
        }
    }
}
