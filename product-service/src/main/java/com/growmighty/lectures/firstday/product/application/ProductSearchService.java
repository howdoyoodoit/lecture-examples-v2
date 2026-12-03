package com.growmighty.lectures.firstday.product.application;

import co.elastic.clients.elasticsearch._types.query_dsl.FieldValueFactorModifier;
import co.elastic.clients.elasticsearch._types.query_dsl.FunctionBoostMode;
import co.elastic.clients.elasticsearch._types.query_dsl.Operator;
import com.growmighty.lectures.firstday.product.infrastructure.search.ProductDocument;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProductSearchService {

    private final ElasticsearchOperations operations;

    public List<ProductDocument> search(String keyword, Double minPrice, Double maxPrice, int page, int size) {
        NativeQuery query = NativeQuery.builder()
            .withQuery(q -> q.functionScore(fs -> fs
                .query(inner -> inner.bool(b -> {
                    // ① 관련도(점수 계산 O): 상품명 가중치 3배 + 오타 허용
                    b.must(m -> m.multiMatch(mm -> mm
                        .query(keyword)
                        .fields("name^3", "description")
                        .fuzziness("AUTO")));
                    // ② 필터(점수 계산 X, 캐시 O): 판매중 + 가격 범위
                    b.filter(f -> f.term(t -> t.field("status").value("ON_SALE")));
                    if (minPrice != null || maxPrice != null) {
                        b.filter(f -> f.range(r -> r.number(n -> {
                            n.field("price");
                            if (minPrice != null) n.gte(minPrice);
                            if (maxPrice != null) n.lte(maxPrice);
                            return n;
                        })));
                    }
                    return b;
                }))
                // ③ 비즈니스 랭킹: 텍스트 점수 + log(1+판매량)×2
                .functions(fn -> fn.fieldValueFactor(fv -> fv
                    .field("salesCount")
                    .modifier(FieldValueFactorModifier.Log1p)
                    .factor(2.0)
                    .missing(0.0)))
                .boostMode(FunctionBoostMode.Sum)))
            .withPageable(PageRequest.of(page, size))
            .build();

        SearchHits<ProductDocument> hits = operations.search(query, ProductDocument.class);
        return hits.getSearchHits().stream().map(h -> h.getContent()).toList();
    }

    public List<String> autocomplete(String prefix) {
        // 작성자 Codex | 2026-12-03 00:16 KST
        // 판매 종료 상품이 자동완성에 남지 않도록 일반 검색과 같은 판매 상태 조건을 적용한다.
        NativeQuery query = NativeQuery.builder()
            .withQuery(q -> q.bool(b -> b
                .must(m -> m.match(match -> match.field("name.auto").query(prefix).operator(Operator.And)))
                .filter(f -> f.term(t -> t.field("status").value("ON_SALE")))))
            .withPageable(PageRequest.of(0, 10))
            .build();
        return operations.search(query, ProductDocument.class)
            .getSearchHits().stream()
            .map(h -> h.getContent().getName())
            .distinct()
            .toList();
    }
}
