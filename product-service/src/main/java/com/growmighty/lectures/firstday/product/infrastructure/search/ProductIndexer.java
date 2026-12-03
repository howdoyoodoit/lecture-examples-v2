package com.growmighty.lectures.firstday.product.infrastructure.search;

import com.growmighty.lectures.firstday.product.domain.event.ProductChangedEvent;
import com.growmighty.lectures.firstday.product.domain.ProductRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
    private final ProductElasticSearchRepository elasticSearchRepository;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)      // ★ 커밋 성공 후에만 실행
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true) // 커밋된 tx는 끝났으므로 새 tx로 조회
    public void handle(ProductChangedEvent event) {
        try {
            Long productId = event.productId();
            // 작성자 Codex | 작성 정보 기록 2026-12-02 23:36 KST
            // 커밋된 DB 상태를 기준으로 색인을 동기화한다.
            // 판매 종료 상품은 상태를 저장하고, DB에서 삭제된 상품은 남아 있는 색인 문서를 제거한다.
            productRepository.findById(productId).ifPresentOrElse(
                product -> elasticSearchRepository.save(ProductDocument.from(product)),
                () -> elasticSearchRepository.deleteById(productId));
            log.info("색인 동기화 완료 productId={}", productId);
        } catch (Exception e) {
            // ★ 예외를 삼킨다 = "검색 색인 실패가 본 업무(등록/주문)를 죽이지 않는다"
            //   대가: 이벤트 유실 가능 → Step 6에서 일부러 재현하고, 재색인(3-4)으로 보정한다
            log.error("검색 색인 실패 productId={} — 재색인 배치로 보정 필요", event.productId(), e);
        }
    }
}
