# Smart Model Catalog Service

Quarkus ve gRPC ile geliştirilmiş, Smart Model ve bunlara bağlı Smart Feature kayıtlarını PostgreSQL'de saklayan Kubernetes mikroservisi.

## Teknolojiler

- Java 21
- Quarkus 3.40.1.2 LTS
- gRPC / Protocol Buffers
- Hibernate ORM with Panache
- PostgreSQL ve Flyway
- Kubernetes

## API

| Service | RPC | Sonuç |
|---|---|---|
| `SmartModelService` | `CreateSmartModel` | Oluşturulan Smart Model |
| `SmartModelService` | `GetSmartModel` | Model ve bağlı feature'lar |
| `SmartModelService` | `SearchSmartModels` | Filtrelerle eşleşen modeller (sayfalı) |
| `SmartFeatureService` | `CreateSmartFeature` | Oluşturulan Smart Feature |
| `SmartFeatureService` | `GetSmartFeature` | Identifier ile feature |
| `SmartFeatureService` | `SearchSmartFeatures` | Filtrelerle eşleşen feature'lar |

Create isteklerinde `identifier` ve `smart_model_identifier` 120 karakteri aşamaz; alfanümerik karakterle başlamalı ve yalnızca harf, rakam, `.`, `_`, `:` ve `-` içermelidir. `name` en fazla 200, `type` ve `category` en fazla 80 karakterdir. Zorunlu alanlar boş bırakılamaz. Bu sınırlar veritabanı kolonlarıyla aynıdır. Tekrarlanan identifier için gRPC `ALREADY_EXISTS`, geçersiz alanlar için `INVALID_ARGUMENT` döner. Uygulama ön kontrolü hızlı geri bildirim sağlar; eşzamanlı isteklerde son güvence veritabanı primary key constraint'idir.

Arama alanları `identifier`, `name`, `type` ve `category` değerlerini exact-match olarak kullanır. Feature araması ayrıca `smart_model_identifier` kabul eder. Filtre verilmezse bütün kayıtlar eşleşir. Smart Model araması `page_size` ve `page_token` ile sayfalanır: varsayılan sayfa boyutu 20, izin verilen en yüksek değer 100'dür. Yanıttaki `next_page_token`, sonraki sayfayı almak için aynı filtreler ve `page_size` ile tekrar gönderilir; boş token başka sayfa olmadığını belirtir.

## Test ve build

Gereksinim: Java 21. Maven kurulumu gerekmez; Maven Wrapper projededir.

```bash
./mvnw test
./mvnw clean package
```

Test profili H2'yi PostgreSQL uyumluluk modunda kullanır. Üretim ve Kubernetes çalışma zamanı PostgreSQL kullanır.

Test paketi unit ve gRPC integration testlerinden oluşur. Model ve feature oluşturma, getirme, arama, sayfalama, geçersiz sayfa token'ı, zorunlu alanlar, kolon uzunluğu sınırları, identifier formatı, duplicate identifier, eşzamanlı create ve bulunamayan kaynak senaryolarını kapsar. Eşzamanlı create testi aynı identifier ile iki gRPC isteği gönderir ve bir başarılı yanıt ile bir `ALREADY_EXISTS` yanıtı bekler.

## Docker ile çalıştırma

Önce uygulamayı paketleyip image oluşturun:

```bash
./mvnw clean package
docker build -f src/main/docker/Dockerfile.jvm -t smart-model-catalog-service:local .
```

PostgreSQL ve uygulamayı çalıştırın:

```bash
docker network create smart-model-catalog

docker run -d --name smart-model-postgres \
  --network smart-model-catalog \
  -e POSTGRES_DB=smartcatalog \
  -e POSTGRES_USER=smartcatalog \
  -e POSTGRES_PASSWORD=smartcatalog \
  postgres:17-alpine

docker run -d --name smart-model-catalog \
  --network smart-model-catalog \
  -p 8080:8080 \
  -p 9000:9000 \
  -e DB_JDBC_URL=jdbc:postgresql://smart-model-postgres:5432/smartcatalog \
  -e DB_USERNAME=smartcatalog \
  -e DB_PASSWORD=smartcatalog \
  smart-model-catalog-service:local
```

Hazırlık ve sağlık kontrolleri:

```bash
curl --fail http://localhost:8080/q/health/ready
grpcurl -plaintext localhost:9000 list
```

## gRPC örnekleri

Reflection açıktır; `grpcurl` için ayrıca descriptor dosyası gerekmez.

Model oluşturma:

```bash
grpcurl -plaintext \
  -d '{"identifier":"test-sensor","name":"Test Sensor","type":"DEVICE","category":"SENSOR"}' \
  localhost:9000 smartcatalog.v1.SmartModelService/CreateSmartModel
```

Model getirme:

```bash
grpcurl -plaintext \
  -d '{"identifier":"test-sensor"}' \
  localhost:9000 smartcatalog.v1.SmartModelService/GetSmartModel
```

Model arama:

**İlk sayfa:**

```bash
grpcurl -plaintext \
  -d '{"type":"DEVICE","category":"SENSOR","pageSize":20}' \
  localhost:9000 smartcatalog.v1.SmartModelService/SearchSmartModels
```

**Sonraki sayfa:**

`nextPageToken`, ilk yanıtın sonraki sayfa için verdiği devam token'ıdır. Bu değeri `pageToken` olarak gönderin. Token gelmiyorsa başka sayfa yoktur.

```bash
grpcurl -plaintext \
  -d '{"type":"DEVICE","category":"SENSOR","pageSize":20,"pageToken":"NEXT_PAGE_TOKEN"}' \
  localhost:9000 smartcatalog.v1.SmartModelService/SearchSmartModels
```

Feature oluşturma:

```bash
grpcurl -plaintext \
  -d '{"identifier":"read-value","smartModelIdentifier":"test-sensor","name":"Read Value","type":"QUERY","category":"SENSOR"}' \
  localhost:9000 smartcatalog.v1.SmartFeatureService/CreateSmartFeature
```

Feature arama:

```bash
grpcurl -plaintext \
  -d '{"smartModelIdentifier":"test-sensor"}' \
  localhost:9000 smartcatalog.v1.SmartFeatureService/SearchSmartFeatures
```

## Kubernetes / Minikube

Image'i Minikube içine yükleyip manifesti uygulayın:

```bash
minikube start
minikube image load smart-model-catalog-service:local
kubectl apply -f k8s/catalog.yaml
kubectl rollout status statefulset/postgres
kubectl rollout status deployment/smart-model-catalog
```

Servisi yerel makineye yönlendirin:

```bash
kubectl port-forward service/smart-model-catalog 9000:9000 8080:8080
```

Başka bir terminalde doğrulayın:

```bash
curl --fail http://localhost:8080/q/health/ready
grpcurl -plaintext localhost:9000 list
grpcurl -plaintext -d '{}' \
  localhost:9000 smartcatalog.v1.SmartModelService/SearchSmartModels
```

Uygulama ilk başlangıçta kamera, akıllı saat, hava durumu ve film servisi örneklerini feature'larıyla birlikte idempotent biçimde ekler.

### Kubernetes smoke testleri

Smoke testleri Kubernetes kümesi içinde çalışan bir Job olarak yürütülür. Testler HTTP readiness, gRPC reflection, Smart Model ve Smart Feature CRUD işlemleri, model-feature ilişkisi, duplicate identifier (`ALREADY_EXISTS`), geçersiz identifier uzunluğu (`INVALID_ARGUMENT`), aynı identifier ile eşzamanlı create (bir başarı ve bir `ALREADY_EXISTS`) ve sayfalama davranışını doğrular.

Smoke test imajını Minikube ortamında oluşturun:

```bash
minikube image build -t smart-model-catalog-smoke:local -f src/main/docker/Dockerfile.k8s-smoke .
```

Smoke test Job'unu çalıştırın:

```bash
kubectl delete job smart-model-catalog-smoke --ignore-not-found
kubectl apply -f k8s/smoke-test.yaml
kubectl wait --for=condition=complete job/smart-model-catalog-smoke --timeout=300s
kubectl logs job/smart-model-catalog-smoke
```

Job başarısız olursa detayları ve pod loglarını inceleyin:

```bash
kubectl describe job smart-model-catalog-smoke
kubectl get pods -l job-name=smart-model-catalog-smoke
kubectl logs job/smart-model-catalog-smoke
```

Smoke testleri `smoke-k8s-model` ve `smoke-k8s-feature` tanımlayıcılarını kullanır. Veri kalıcılığını doğrulamak için uygulama deployment'ını yeniden başlatıp Job'u tekrar çalıştırabilirsiniz:

```bash
kubectl rollout restart deployment/smart-model-catalog
kubectl rollout status deployment/smart-model-catalog
kubectl delete job smart-model-catalog-smoke --ignore-not-found
kubectl apply -f k8s/smoke-test.yaml
kubectl wait --for=condition=complete job/smart-model-catalog-smoke --timeout=300s
kubectl logs job/smart-model-catalog-smoke
```

