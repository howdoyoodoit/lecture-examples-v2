FROM docker.elastic.co/elasticsearch/elasticsearch:9.0.3

# 한국어 형태소 분석기 nori 설치 (공식 이미지에는 미포함)
RUN bin/elasticsearch-plugin install --batch analysis-nori
