package com.growmighty.lectures.firstday.product.infrastructure.search;

import org.springframework.data.elasticsearch.repository.ElasticsearchRepository;

public interface ProductElasticSearchRepository extends ElasticsearchRepository<ProductDocument, Long> {
}
