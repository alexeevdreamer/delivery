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

## Kafka: создание заказа из подтверждённой корзины

`BasketEventsConsumer` читает `basket.events` по [Protobuf-контракту Basket](https://gitlab.com/microarch-ru/ddd-in-practice/system-design/-/raw/main/services/basket/contracts/basket_events.proto?ref_type=heads).
Тело сообщения — бинарный Protobuf (`BasketConfirmedIntegrationEvent`), как в
[отправителе fake-basket](https://gitlab.com/microarch-ru/ddd-in-practice/microservices/generic/fake-basket/-/blob/main/FakeBasketApp.Api/Adapters/Http/BasketController.cs).
Consumer преобразует `basket_id`, адрес и объём в `CreateOrderCommand`, затем вызывает `CreateOrderHandler`.
ID корзины становится ID заказа; Geo определяет координаты по адресу.

Подключение задаётся через `KAFKA_HOST` (по умолчанию `localhost:9092`),
`KAFKA_BASKET_EVENTS_TOPIC` (`basket.events`) и `KAFKA_CONSUMER_GROUP` (`delivery-group`).
Для запуска без Kafka можно установить `KAFKA_CONSUMER_ENABLED=false`.
Имя топика в `ApplicationProperties` соответствует настройке `app.kafka.basket-events-topic`.

Автоматический commit выключен; offset фиксируется после успешной обработки записи.
Повторный `basket_id` подтверждается без создания дубликата.
При сбое Geo или БД запись повторяется с паузой в секунду до успеха; последующие записи этой партиции ждут.
Повреждённый Protobuf и неверные данные команды записываются в журнал и пропускаются.
События с другим заголовком `event_type` пропускаются. Отдельная очередь отклонённых сообщений не используется.

После запуска PostgreSQL, Kafka, Geo и fake-basket из инфраструктуры курса оформите корзину:

```sh
curl --location --request POST http://localhost:8089/api/v1/baskets/checkout --data ''
curl http://localhost:8082/api/v1/orders/active
```

Сообщение можно посмотреть в Kowl: `http://localhost:8087/topics`.
`mvn clean test` поднимает встроенный Kafka-брокер, тестовый gRPC Geo и H2;
проверяет создание заказа, повторную доставку, повтор после сбоя Geo и обработку некорректных событий без Docker.

## Kafka: события назначения и завершения заказа

Успешные `Order.assign()` и `Order.complete()` добавляют доменные события в агрегат.
Application use case сохраняет Order и Courier и передаёт события в `DomainEventPublisher`.
`OrderDomainEventHandler` выполняется после commit транзакции и вызывает порт `OrderEventsPublisher`.
Порт реализован `OrderEventsKafkaProducer`; доменная модель и обработчики не зависят от Kafka.
При восстановлении Order из БД исторические переходы не создают уведомлений.

В `KAFKA_ORDER_EVENTS_TOPIC` (по умолчанию `order.events`) публикуются
`OrderAssignedIntegrationEvent` и `OrderCompletedIntegrationEvent` по
[контракту задания](https://gitlab.com/microarch-ru/ddd-in-practice/system-design/-/raw/main/services/delivery/contracts/order_events.proto?ref_type=heads).
Ключ Kafka — ID заказа, тело — бинарный Protobuf с `order_id`.
Заголовки `event_type`, `event_id`, `occurred_at` различают тип события и содержат его метаданные;
`json` содержит читаемую копию для Kowl. Producer ждёт подтверждение брокера, включает `acks=all`
и идемпотентные повторы. Ожидание результата ограничено `KAFKA_PUBLISH_TIMEOUT_MILLIS` (10000 мс).

При откате транзакции сообщения не публикуются. Outbox пока не реализован:
остановка процесса или окончательная ошибка Kafka после commit может привести к потере уведомления,
при этом сохранённый статус заказа не откатывается. Идемпотентность Kafka не закрывает этот промежуток.

Для ручной проверки создайте заказ и курьера, дождитесь назначения, переместите курьера
к заказу шагами по одной клетке и завершите его через HTTP:

```text
POST /api/v1/couriers/{courierId}/orders/{orderId}/complete
```

В Kowl (`http://localhost:8087/topics`) откройте `order.events`: должны появиться события
назначения и завершения с одним order_id и разными event_type.
[Открытый consumer Notification](https://gitlab.com/microarch-ru/ddd-in-practice/microservices/generic/notification/-/blob/main/NotificationApp.Api/Adapters/Kafka/OrderStatusChanged/Consumer.cs) на момент проверки использует
`order.status.changed` с JSON; реализация Delivery следует контракту текущего задания `order.events`.
Совместимость с развёрнутым Notification следует проверить на актуальной инфраструктуре курса.

`mvn clean test` проверяет отправку обоих Protobuf-событий на встроенном Kafka-брокере,
отсутствие сообщений до commit и после rollback, отсутствие новых событий при восстановлении Order
и очистку событий агрегата после передачи publisher-у.

## Лицензия

Код распространяется под лицензией [MIT](./LICENSE).  
© 2025 microarch.ru
