package com.growmighty.lectures.firstday.product.application;

import com.growmighty.lectures.firstday.product.application.port.ProductIndexPort;
import com.growmighty.lectures.firstday.product.domain.Product;
import com.growmighty.lectures.firstday.product.domain.ProductRepository;
import com.growmighty.lectures.firstday.product.infrastructure.search.ProductDocument;
import com.growmighty.lectures.firstday.product.infrastructure.search.ProductSearchRepository;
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
    private final ProductIndexPort indexPort;

    @Transactional(readOnly = true)
    public long reindexAll() {
        List<Product> products = productRepository.findAll();
        indexPort.indexAll(products);
        log.info("전체 재색인 완료: {}건", products.size());
        return products.size();
    }
}
