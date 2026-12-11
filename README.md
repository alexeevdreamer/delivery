# Демо проект к курсу "Domain Driven Design и Clean Architecture на языке Java"
📚 Подробнее о курсе: [microarch.ru/courses/ddd/languages/java](https://microarch.ru/courses/ddd/languages/java?utm_source=gitlab&utm_medium=repository)

---

## Условия использования

Вы можете использовать и модифицировать данный код **в образовательных целях**, при условии сохранения ссылки на курс и оригинального источника.

---

# Запросы к БД
```
SELECT * public.assignments;
SELECT * FROM public.couriers;
SELECT * FROM public.orders;
SELECT * public.outbox;
```

# Очистка БД (все кроме справочников)
```
DELETE FROM public.assignments;
DELETE FROM public.couriers;
DELETE FROM public.orders;

DELETE FROM public.outbox;
```

# Генерация HTTP сервера
```
mvn clean compile
```

# Генерация gRPC клиента из Protobuf
```
mvn clean compile
```

## Geo: создание заказа по адресу

`src/main/proto/geo.proto` содержит [контракт Geo](https://gitlab.com/microarch-ru/ddd-in-practice/system-design/-/raw/main/services/geo/contracts/geo.proto?ref_type=heads).
Maven генерирует `clients.geo.GeoGrpc` и `GeoProto` в `target/generated-sources/protobuf`.
`CreateOrderHandler` получает координаты через порт `GeoService`, который реализован адаптером `GeoGrpcAdapter`.
Контракт Geo принимает только улицу из адреса. Случайные координаты больше не используются.

Для обычного запуска нужны PostgreSQL и Geo из [инфраструктуры курса](https://gitlab.com/microarch-ru/ddd-in-practice/infrastructure).
Параметры подключения: `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`,
`GEO_SERVICE_GRPC_HOST` (по умолчанию `localhost`), `GEO_SERVICE_GRPC_PORT` (`5004`),
`GEO_SERVICE_GRPC_TIMEOUT_MILLIS` (`2000`). После настройки:

```sh
mvn spring-boot:run
```

Создайте заказ с новым UUID. Для улицы «Серверная» Geo возвращает `(6,6)`:

```sh
curl -X POST http://localhost:8082/api/v1/orders \
  -H 'Content-Type: application/json' \
  -d '{"id":"5478db72-8dd2-4d3c-8c9e-1f5c37ae9200","address":{"country":"Россия","city":"Москва","street":"Серверная","house":"1","apartment":"2"},"volume":3}'
curl http://localhost:8082/api/v1/orders/active
```

Если Geo недоступен, не отвечает за отведённое время или возвращает неверные координаты,
API отвечает `500`, а заказ не сохраняется.
`mvn clean test` проверяет HTTP → gRPC → сохранение на H2 с локальным тестовым Geo-сервером.

# Генерация интеграционных событий Kafka из Protobuf
```
mvn clean compile
```

## Лицензия

Код распространяется под лицензией [MIT](./LICENSE).  
© 2025 microarch.ru
