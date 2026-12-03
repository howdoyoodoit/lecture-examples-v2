package com.growmighty.lectures.firstday.product.application;

import com.growmighty.lectures.firstday.common.exception.EntityNotFoundException;
import com.growmighty.lectures.firstday.product.application.dto.ProductInfo;
import com.growmighty.lectures.firstday.product.application.dto.RegisterProductCommand;
import com.growmighty.lectures.firstday.product.domain.event.ProductChangedEvent;
import com.growmighty.lectures.firstday.product.domain.Product;
import com.growmighty.lectures.firstday.product.domain.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class ProductService {
    private final ProductRepository productRepository;
    private final ApplicationEventPublisher eventPublisher;   // ★ 추가

    @Transactional
    public ProductInfo register(RegisterProductCommand command) {
        Product product = Product.register(
            command.sellerId(), command.name(), command.price(), command.stockQuantity(), command.description());
        ProductInfo info = ProductInfo.from(productRepository.save(product));
        eventPublisher.publishEvent(new ProductChangedEvent(info.id()));   // ★
        return info;
    }

    @Transactional
    public ProductInfo changePrice(Long productId, BigDecimal newPrice) {
        Product product = getProductEntity(productId);
        product.changePrice(newPrice);
        eventPublisher.publishEvent(new ProductChangedEvent(productId));   // ★
        return ProductInfo.from(product);
    }

    @Transactional
    public void decreaseStock(Long productId, int quantity) {
        getProductEntity(productId).decreaseStock(quantity);
        eventPublisher.publishEvent(new ProductChangedEvent(productId));   // ★
    }

    @Transactional
    public void restoreStock(Long productId, int quantity) {
        getProductEntity(productId).restoreStock(quantity);
        eventPublisher.publishEvent(new ProductChangedEvent(productId));   // ★
    }

    @Transactional
    public ProductInfo discontinue(Long productId) {
        Product product = getProductEntity(productId);
        // 트랜잭션에서 조회한 상품의 상태를 바꾸면 JPA가 커밋할 때 DB에 반영한다.
        product.discontinue();
        // 커밋 후 색인 리스너가 상품을 다시 읽어 판매 종료 상태를 검색 문서에 반영한다.
        eventPublisher.publishEvent(new ProductChangedEvent(productId));
        return ProductInfo.from(product);
    }

    // 작성자 Codex | 2026-12-02 23:38 KST
    @Transactional
    public void delete(Long productId) {
        Product product = getProductEntity(productId);
        productRepository.delete(product);
        // DB 삭제가 커밋된 뒤에만 리스너가 같은 ID의 검색 문서를 제거하도록 이벤트를 발행한다.
        eventPublisher.publishEvent(new ProductChangedEvent(productId));
    }

    @Transactional(readOnly = true)
    public ProductInfo getProductInfo(Long productId) {
        return ProductInfo.from(getProductEntity(productId));
    }

    private Product getProductEntity(Long productId) {
        return productRepository.findById(productId)
            .orElseThrow(() -> new EntityNotFoundException("존재하지 않는 상품입니다. productId=" + productId));
    }
}
