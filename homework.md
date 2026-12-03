# 검색 챌린지 과제

## 1. 기본

### 문제

`ProductSearchResponse` DTO를 분리하고, 게이트웨이에서 `/internal/**` 요청을 차단한다. 상품 검색에 사용하는 동의어 사전에 도메인 용어 그룹 5개를 추가한다.

### 풀이 1. 검색 응답 DTO 분리

`ProductDocument`는 Elasticsearch에 저장할 필드와 분석기 설정을 정의하는 색인 문서 모델이다. 기존 검색 컨트롤러는 이 객체를 그대로 반환했기 때문에 색인 문서의 필드 변경이 API 응답에도 영향을 줄 수 있었다.

기존 `ProductResponse`와 같은 방식으로 `presentation.dto`에 `ProductSearchResponse`를 Java `record`로 만들었다. 기존 호출자가 같은 JSON 필드를 받을 수 있도록 `id`, `sellerId`, `name`, `description`, `price`, `status`, `salesCount`의 이름과 타입을 유지했다. `salesCount`는 기존에 공개하던 판매량이며, Elasticsearch가 계산하는 검색 점수는 응답에 포함하지 않는다.

`ProductSearchController`에서 검색 결과를 받아 `.map(...)`으로 문서 한 건씩 DTO로 변환하고, `.toList()`로 모아서 `ApiResponse.ok(...)`에 담았다. 변환 이유는 DTO와 컨트롤러에 주석으로 남겼다.

**검증**
`product-service` 컴파일이 통과했다. 게이트웨이에서 키보드를 검색했을 때 `200 OK`와 상품 두 건을 받았고, 응답에서 기존 필드 7개를 확인했다.

### 풀이 2. 게이트웨이에서 내부 경로 차단

재색인 메서드의 `/internal/reindex`에 컨트롤러의 공통 경로 `/products/search`가 붙어서 실제 요청 경로는 `/products/search/internal/reindex`가 된다. 따라서 루트의 `/internal/**`와 `/products/search/internal/**`를 각각 검사해야 한다.

게이트웨이에 `InternalPathBlockFilter`를 추가했다. 라우트가 선택되기 전에 요청 경로를 검사하고, 차단 대상이면 `403 Forbidden` 응답을 완료한다. 나머지 요청은 `chain.filter(exchange)`로 다음 단계에 넘긴다. 필터의 실행 순서와 두 패턴을 검사하는 이유는 코드에 주석으로 남겼다.

**검증**
게이트웨이의 실제 포트는 `8000`이다. `8080`에서의 연결 실패를 확인한 뒤 게이트웨이 포트로 다시 요청했다. `8081`은 상품 서비스에 직접 연결되는 포트다.

| 게이트웨이 요청 | 결과 |
| --- | --- |
| `GET /internal/health` | `403 Forbidden` |
| `POST /products/search/internal/reindex` | `403 Forbidden` |
| `GET /products/search?keyword=키보드` | `200 OK`, `X-Passed-Through: gateway-server` |

### 풀이 3. 상품 동의어 사전 확장

`product-settings.json`의 `product_synonyms`에 구매자가 같은 상품이나 기능을 찾을 때 바꿔 쓸 수 있는 한글·영문 표현을 추가했다.

| 도메인 용어 | 동의어 |
| --- | --- |
| 웹캠 | webcam |
| 블루투스 | bluetooth |
| 모니터 | monitor |
| 헤드셋 | headset |
| 마이크 | microphone |

동의어 필터는 검색 분석기인 `korean_search`에서 사용한다. 수정한 JSON 파일은 이미 생성된 `products` 인덱스의 설정에 자동 반영되지 않았다. 상품 재색인 API도 문서만 다시 저장하므로 설정은 별도로 갱신했다.

1. Kibana Dev Tools에서 `POST products/_analyze`로 `webcam`을 분석했을 때 `webcam` 토큰만 나왔다.

   ~~~http
   POST products/_analyze
   {
     "analyzer": "korean_search",
     "text": "webcam"
   }
   ~~~

2. 임시 인덱스에 `웹캠, webcam` 규칙을 넣고 같은 검색어를 분석해 두 토큰이 모두 나오는 것을 확인했다.

   ~~~http
   PUT products-synonym-check
   {
     "settings": {
       "analysis": {
         "tokenizer": {
           "korean_search_tokenizer": {
             "type": "nori_tokenizer",
             "decompound_mode": "discard"
           }
         },
         "filter": {
           "product_synonyms": {
             "type": "synonym_graph",
             "synonyms": ["웹캠, webcam"]
           }
         },
         "analyzer": {
           "korean_search": {
             "type": "custom",
             "tokenizer": "korean_search_tokenizer",
             "filter": ["lowercase", "product_synonyms"]
           }
         }
       }
     }
   }

   POST products-synonym-check/_analyze
   {
     "analyzer": "korean_search",
     "text": "webcam"
   }
   ~~~

3. 로컬 `products` 인덱스를 `_close`로 닫고, `PUT products/_settings`로 기존 6개와 새 5개를 포함한 전체 목록을 적용했다. 이후 `_open`으로 인덱스를 다시 열었다.

   인덱스가 닫혀 있는 동안에는 검색과 색인이 잠시 멈춘다. 아래 요청을 순서대로 하나씩 실행한다. 설정 갱신에 실패해도 `_open`을 실행해 검색을 복구한다.

   ~~~http
   POST products/_close

   PUT products/_settings
   {
     "index.analysis.filter.product_synonyms.synonyms": [
       "노트북, 랩탑, laptop",
       "핸드폰, 휴대폰, 스마트폰",
       "키보드, keyboard",
       "마우스, mouse",
       "이어폰, 이어버드, earphone",
       "무선, 와이어리스, wireless",
       "웹캠, webcam",
       "블루투스, bluetooth",
       "모니터, monitor",
       "헤드셋, headset",
       "마이크, microphone"
     ]
   }

   POST products/_open
   ~~~

4. `GET products/_settings`를 다시 호출해 실제 인덱스에 동의어 그룹 11개가 등록된 것을 확인했다. PowerShell의 `$settings` 변수는 이전 응답을 담고 있으므로 적용 후에는 다시 조회해야 한다.

   ~~~http
   GET products/_settings
   ~~~

   PowerShell에서도 현재 설정을 다시 받아 목록과 개수를 확인할 수 있다.

   ~~~powershell
   $es = 'http://localhost:9200'
   [Console]::OutputEncoding = [System.Text.Encoding]::UTF8
   $settings = curl.exe -fsS "$es/products/_settings" | ConvertFrom-Json
   $synonyms = $settings.products.settings.index.analysis.filter.product_synonyms.synonyms
   $synonyms
   $synonyms.Count
   ~~~

## 2. 정합성

### 문제
2. **[정합성]** 상품 삭제/판매종료 시 색인 제거 또는 `status` 반영 — "검색에서 안 보이게"의 두 가지 방식(delete vs filter) 비교

상품을 DB에서 삭제하거나 판매 종료하면 검색에서도 보이지 않게 한다. 
Elasticsearch 문서를 지우는 방식(delete)과 문서에 상태를 반영한 뒤 검색에서 제외하는 방식(filter)을 비교한다.

### 기존 동작과 풀이 방향

일반 검색에는 이미 `status = ON_SALE` 조건이 있었다. 하지만 DB에서 판매 종료 상태를 저장해도 Elasticsearch가 이전 상태를 가지고 있으면 상품은 검색에 계속 노출된다. 자동완성에는 판매 상태 조건이 없었다. 기존 색인 리스너는 DB에 상품이 있을 때만 색인을 저장했기 때문에, 상품이 삭제된 경우 기존 문서가 남을 수 있었다.

- **판매 종료** · `PATCH /products/{productId}/discontinue`가 `ProductService.discontinue()`를 호출한다. 도메인의 `Product.discontinue()`로 상태를 `DISCONTINUED`로 변경하고 `ProductChangedEvent`를 발행한다. JPA는 커밋 때 상태를 DB에 반영한다.
- **상품 삭제** · `DELETE /products/{productId}`가 `ProductService.delete()`를 호출한다. 상품을 조회한 뒤 `ProductRepository`를 통해 JPA에서 삭제하고 같은 변경 이벤트를 발행한다.
- **색인 동기화** · `ProductIndexer`는 DB 커밋에 성공한 뒤 새 트랜잭션에서 상품을 다시 읽는다. 상품이 있으면 현재 상태로 문서를 저장하고, 상품이 없으면 같은 ID의 Elasticsearch 문서를 삭제한다.
- **검색과 자동완성** · 일반 검색의 `ON_SALE` 조건을 활용하고, 자동완성에는 상품명 접두어 조건과 함께 같은 상태 필터를 추가했다. 판매 종료와 품절 상태는 자동완성에서도 제외된다.

### 검증 1. 판매 종료 후 일반 검색에서 제외

상품 서비스는 `8081`, Elasticsearch는 `9200`에서 확인했다. 아래 명령은 PowerShell에서 실행하는 형태로 정리했다. 상품 ID는 등록 응답에서 확인한다. 실습에서는 `13`이었다.

~~~powershell
'{"sellerId":1,"name":"discontinuetest20261202232952","price":10000,"stockQuantity":5,"description":"Search filter test"}' |
    curl.exe -sS -H 'Content-Type: application/json' --data-binary '@-' 'http://localhost:8081/products'
curl.exe -sS 'http://localhost:8081/products/search?keyword=discontinuetest20261202232952'
~~~

등록 응답에서 `id: 13`, `status: ON_SALE`, `orderable: true`를 확인했다. 일반 검색에서도 같은 상품이 조회됐다. 다음은 관측한 검색 결과를 JSON으로 정리한 것이다.

~~~json
{"success":true,"data":[{"id":13,"sellerId":1,"name":"discontinuetest20261202232952","description":"Search filter test","price":10000.0,"status":"ON_SALE","salesCount":0}]}
~~~

같은 상품을 판매 종료하고 일반 검색과 색인 문서를 각각 조회했다.

~~~powershell
curl.exe -sS -X PATCH 'http://localhost:8081/products/13/discontinue'
curl.exe -sS 'http://localhost:8081/products/search?keyword=discontinuetest20261202232952'
curl.exe -sS 'http://localhost:9200/products/_doc/13?filter_path=found,_source.status'
~~~

| 요청 | 확인한 응답 |
| --- | --- |
| 판매 종료 | `id: 13`, `status: DISCONTINUED`, `orderable: false` |
| 일반 검색 | `{"success":true,"data":[]}` |
| Elasticsearch 문서 조회 | `{"found":true,"_source":{"status":"DISCONTINUED"}}` |

일반 검색에서 상품이 사라져도 색인 문서는 유지됐다. 검색의 `ON_SALE` 조건이 이 문서를 제외한 것이다.

### 검증 2. 상품 삭제 후 색인 문서 제거

처음에는 서비스를 재시작한 뒤 앞 실험의 상품 ID `13`을 그대로 사용했다.

~~~powershell
curl.exe -i -X DELETE 'http://localhost:8081/products/13'
curl.exe -i 'http://localhost:9200/products/_doc/13'
~~~

삭제 요청은 `404`와 아래 응답을 반환했다. 같은 ID를 Elasticsearch에서 조회하면 `200 OK`, `found: true`, `status: DISCONTINUED`였다.

~~~json
{"success":false,"error":{"code":"C003","message":"존재하지 않는 상품입니다. productId=13"}}
~~~

상품 서비스에서 해당 ID의 상품을 찾지 못했으므로 삭제 이벤트가 발행되지 않았다. DB 초기화 여부는 확인하지 못했다. 삭제 경로를 검증하기 위해 새 상품을 등록하고 서비스 재시작 없이 이어서 요청했다.

~~~powershell
'{"sellerId":1,"name":"deletecheck","price":10000,"stockQuantity":5,"description":"Delete test"}' |
    curl.exe -sS -H 'Content-Type: application/json' --data-binary '@-' 'http://localhost:8081/products'
curl.exe -sS 'http://localhost:9200/products/_doc/13?filter_path=found,_source.name,_source.status'
curl.exe -i -X DELETE 'http://localhost:8081/products/13'
curl.exe -i 'http://localhost:9200/products/_doc/13?filter_path=found'
~~~

| 요청 | 확인한 응답 |
| --- | --- |
| 상품 등록 | `id: 13`, `name: deletecheck`, `status: ON_SALE` |
| 삭제 전 색인 조회 | `{"found":true,"_source":{"name":"deletecheck","status":"ON_SALE"}}` |
| 상품 삭제 | `200`, `{"success":true}` |
| 삭제 후 색인 조회 | `404 Not Found`, `{"found":false}` |

이번에도 ID가 `13`이었으므로 삭제 전에 색인 문서의 이름까지 조회해 방금 등록한 상품인지 확인했다.

### 검증 3. 판매 종료 후 자동완성에서도 제외

자동완성 변경을 반영한 뒤 실습 상품을 새로 등록하고, 판매 종료 전후에 같은 접두어로 요청했다.

~~~powershell
'{"sellerId":1,"name":"autocheck","price":10000,"stockQuantity":5,"description":"Autocomplete test"}' |
    curl.exe -sS -H 'Content-Type: application/json' --data-binary '@-' 'http://localhost:8081/products'
curl.exe -sS 'http://localhost:8081/products/search/autocomplete?prefix=autocheck'
curl.exe -sS -X PATCH 'http://localhost:8081/products/13/discontinue'
curl.exe -sS 'http://localhost:8081/products/search/autocomplete?prefix=autocheck'
~~~

| 요청 | 확인한 응답 |
| --- | --- |
| 상품 등록 | `id: 13`, `name: autocheck`, `status: ON_SALE` |
| 판매 종료 전 자동완성 | `{"success":true,"data":["autocheck"]}` |
| 판매 종료 | `status: DISCONTINUED`, `orderable: false` |
| 판매 종료 후 자동완성 | `{"success":true,"data":[]}` |

### 두 방식 비교

| 방식 | Elasticsearch에 남는 상태 | 사용자에게 보이지 않는 이유 |
| --- | --- | --- |
| 판매 종료 · filter | 문서가 남고 상태가 `DISCONTINUED`로 바뀜 | 일반 검색과 자동완성이 `ON_SALE` 문서만 선택함 |
| 상품 삭제 · delete | 문서가 제거됨 | 검색과 자동완성에서 조회할 문서가 사라짐 |

`product-service` 컴파일은 통과했다. 위 실험은 Elasticsearch가 정상 동작할 때의 검증이다. DB 커밋 후 색인 반영에 실패한 경우의 자동 복구는 3번 과제에서 다룬다.

