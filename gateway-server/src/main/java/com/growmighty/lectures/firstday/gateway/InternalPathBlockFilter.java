package com.growmighty.lectures.firstday.gateway;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;
import reactor.core.publisher.Mono;

/**
 * 게이트웨이에 들어오는 요청을 검사하고, 내부 운영 경로가 서비스로 전달되는 것을 막는다.
 * WebFilter는 게이트웨이의 라우트가 선택되기 전에 실행된다.
 */
@Component // Spring이 이 클래스를 찾아 게이트웨이의 WebFilter로 등록한다.
@Order(Ordered.HIGHEST_PRECEDENCE) // 다른 필터가 요청을 처리하기 전에 차단 여부를 판단한다.
public class InternalPathBlockFilter implements WebFilter {

    // 경로 패턴은 클래스 초기화 때 한 번 파싱하고, 요청마다 재사용한다.
    // 과제에서 지정한 루트 내부 경로에 적용한다. 예: /internal/health
    private static final PathPattern INTERNAL =
            PathPatternParser.defaultInstance.parse("/internal/**");
    // 재색인 API의 전체 경로는 /products/search/internal/reindex이므로 별도 패턴으로 검사한다.
    private static final PathPattern PRODUCT_SEARCH_INTERNAL =
            PathPatternParser.defaultInstance.parse("/products/search/internal/**");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        // 쿼리 문자열을 제외한 애플리케이션 기준 요청 경로로 차단 여부를 판단한다.
        PathContainer path = exchange.getRequest().getPath().pathWithinApplication();

        if (INTERNAL.matches(path) || PRODUCT_SEARCH_INTERNAL.matches(path)) {
            // 상태 코드를 403으로 지정하고 응답을 완료한다.
            // chain.filter를 호출하지 않으므로 이후 라우팅 단계에도 도달하지 않는다.
            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
            return exchange.getResponse().setComplete();
        }

        // 일반 상품 검색처럼 허용된 요청은 다음 단계로 넘겨 기존 라우팅을 이어간다.
        return chain.filter(exchange);
    }
}
