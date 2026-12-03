package com.growmighty.lectures.firstday.product.infrastructure;

import com.growmighty.lectures.firstday.product.domain.Product;
import com.growmighty.lectures.firstday.product.domain.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class ProductRepositoryAdapter implements ProductRepository {
    private final ProductJpaRepository jpaRepository;

    @Override
    public Product save(Product product) {
        return jpaRepository.save(product);
    }

    @Override
    public Optional<Product> findById(Long id) {
        return jpaRepository.findById(id);
    }

    // 작성자 Codex | 2026-12-02 23:38 KST
    // 실제 DB 삭제는 기존 JPA 저장소에 위임한다.
    @Override
    public void delete(Product product) {
        jpaRepository.delete(product);
    }

    @Override
    public List<Product> findAll() {          // ★ 추가
        return jpaRepository.findAll();
    }
}
