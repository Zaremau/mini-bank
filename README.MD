# Модуль 4
## Анализ производительности (EXPLAIN ANALYZE)

### До добавления индекса (Seq Scan)
![План выполнения запроса без индекса](docs/images/Sec%20Scan.png)

### После добавления составного индекса (Bitmap Index Scan)
![План выполнения запроса с индексом](docs/images/Bitmap%20Scan.png)

### Дополнительные запросы из презентации (слайд 30)
![Запросы из презентации](docs/images/Products%20SQL.png)

# Модуль 5
## Основные сценарии HTTP-запросов

### 200 — успех
![Перевод средств с одного аккаунта на другой](docs/images/transfer%20success.png)

### 400 — невалидная сумма
![В переводе указана отрицательная сумма](docs/images/invalid%20amount.png)

### 404 — счёт не найден
![В переводе указан несуществующий счёт](docs/images/account%20not%20found.png)

### 409 — недостаточно средств
![На счёте недостаточно средств](docs/images/insuficcient%20funds.png)

### 200 — успех GET
![Счёт найден](docs/images/get%20account%20success.png)

# Модуль 6

## Работа с JPA / Hibernate и оптимизация проблемы N+1

При переходе на Hibernate была проверена работа ленивой и жадной загрузки связей (`@OneToMany` / `@ManyToOne`) на примере запроса списка клиентов (`GET /clients`).

### Проблема N+1 (`FetchType.EAGER`)

### Тестовый запрос в Postman
![Запрос GET /clients в Postman](docs/images/get%20clients.png)

При использовании жадной загрузки (`FetchType.EAGER`) для получения списка из `N` клиентов Hibernate выполняет **1 основной запрос** к таблице `clients` и дополнительно **`N` отдельных `SELECT`-запросов** к таблице `accounts` (по одному на каждого клиента):
![Лог SQL-запросов с проблемой N+1](docs/images/n+1.png)

### Решение (`FetchType.LAZY` + `JOIN FETCH`)

### Тестовый запрос в Postman
![Запрос GET /clients в Postman](docs/images/join%20fetch%20postman.png)

После перевода связей на ленивую загрузку (`FetchType.LAZY`) и добавления метода с запросом join fetch Hibernate подгружает связанные счета, только если они требуются в ответе API. В результате выполняется **только 1 SQL-запрос** к таблице `clients`:
![Лог SQL-запросов после перехода на LAZY](docs/images/get%20clients%20join%20fetch.png)

### Удаление аккаунта (` orphanRemoval = true`)
При удалении аккаунта из коллекции клиента он удаляется из базы данных. Пока реализована только логика удаления аккаунта без транзакций и счёт с историей удалить пока нельзя из-за FK.
![Запрос DELETE /clients/665/accounts/2011 в Postman](docs/images/delete%20postman.png)
В базе данных больше нет аккаунта с ID 2011:
![Запрос DELETE accounts/2011 в Postman](docs/images/account%20not%20found%20after%20delete.png)

# Модуль 7.1. Spring

## Циклическая зависимость AccountService и ClientService
По заданию нужно было создать цикл между сервисами, затем разорвать его заменой сервисов на репозитории. В моей реализации этот цикл не возник по двум причинам:

 - DTO вместо сущностей в публичных методах сервисов. AccountService.getAccount(...) возвращает AccountResponse, а не Account. Поэтому ClientService не может вызвать accountService для получения сущности, поэтому не нуждается в нём.
 - fetch в ClientRepository загружает клиента со счетами одним SQL-запросом - ClieМодntService.removeAccountFromClient(...) работает напрямую с репозиторием, без обращения к AccountService.

# Модуль 7.2. Spring

## Spring Data, конфигурация 
Доступ к базе данных осуществляется через интерфейсы Spring Data.
Добавлена конфигурация крупных переводов через @ConfigurationProperties(prefix = "minibank.transfer"), настройки которой можно поменять без пересборки кода. 
В application.yml указаны настройки по-умолчанию. При необходимости их можно поменять через переменные окружения.

# Модуль 9. Тестирование

Проект покрыт юнит- и интеграционными тестами с использованием JUnit 5, Mockito, MockMvc и Testcontainers (PostgreSQL):
- Юнит-тесты сервисов (AccountServiceTest, ClientServiceTest, TransferServiceTest): проверяют бизнес-логику открытия счетов, списания средств, валидацию лимитов переводов, корректность формирования транзакций и отсутствие циклических зависимостей между сервисами (verifyNoMoreInteractions).
- Интеграционные тесты (MiniBankIntegrationTest): тестируют полный цикл обработки запроса POST /transfer на реальной БД PostgreSQL в Docker, включая сценарии с ошибками (404, 409) и откат транзакций (@Transactional) при сбое в середине операции.

![Результат mvn test](docs/images/mvn-test-result.png)

# Модуль 8. Интеграция Apache Kafka

Для асинхронной публикации событий о переводах в проект подключена библиотека **`kafka-clients`** (нативный клиент Apache Kafka без использования `spring-kafka`). После успешного списания и зачисления средств `TransferService` отправляет событие `TransactionEvent` (с уникальным `UUID eventId`) в топик **`transaction-events`**, а фоновый `TransactionEventConsumer` вычитывает его и логирует отправку уведомления.

### Этап 1. Демонстрация уязвимостей базовой конфигурации (до исправлений)

На первом этапе намеренно настроена ненадёжная конфигурация для воспроизведения типичных проблем распределённых систем:
1. **Потеря гарантии доставки (`acks=0`):** продюсер не ждёт подтверждения записи от брокера (в логах возвращается `offset=-1`) и не обрабатывает ошибки в `callback` метода `send()`.
2. **Дублирование побочных эффектов:** консьюмер не проверяет уникальность `eventId`, поэтому при повторной отправке сообщения уведомление отправляется дважды.
3. **Остановка консьюмера на битых данных:** отсутствие `try-catch` при десериализации JSON приводит к тому, что одно некорректное сообщение прерывает цикл опроса и полностью останавливает консьюмер.

#### Лог демонстрации ошибок:
```text
2026-12-19T14:11:33.297+03:00  INFO 40468 --- [ad | producer-1] c.m.kafka.TransactionEventProducer       : Событие перевода отправлено в топик transaction-events [partition=0, offset=-1]
2026-12-19T14:11:33.300+03:00  INFO 40468 --- [ad | producer-1] c.m.kafka.TransactionEventProducer       : Событие перевода отправлено в топик transaction-events [partition=0, offset=-1]
2026-12-19T14:11:33.408+03:00  INFO 40468 --- [pool-2-thread-1] c.m.kafka.TransactionEventConsumer       : Уведомление отправлено: eventId=30152bac-c39f-4f2e-bf18-974fb8480dca, from=1, to=2, amount=100
2026-12-19T14:11:33.408+03:00  INFO 40468 --- [pool-2-thread-1] c.m.kafka.TransactionEventConsumer       : Уведомление отправлено: eventId=30152bac-c39f-4f2e-bf18-974fb8480dca, from=1, to=2, amount=100
2026-12-19T14:11:49.189+03:00  INFO 40468 --- [pool-2-thread-1] o.a.k.c.c.internals.ConsumerCoordinator  : [Consumer clientId=consumer-minibank-consumer-group-1, groupId=minibank-consumer-group] Revoke previously assigned partitions transaction-events-0
2026-12-19T14:11:49.190+03:00  INFO 40468 --- [pool-2-thread-1] o.a.k.c.c.internals.ConsumerCoordinator  : [Consumer clientId=consumer-minibank-consumer-group-1, groupId=minibank-consumer-group] Member consumer-minibank-consumer-group-1-990381ea-be07-4a39-a74e-0143ce5f6563 sending LeaveGroup request to coordinator localhost:9092 (id: 2147483646 rack: null) due to the consumer is being closed
```
### Этап 2. Прафильная конфигурация, идемпотентность и DLQ (после исправлений)

Для устранения выявленных проблем архитектура продюсера и консьюмера доработана:
1. **Гарантия доставки и идемпотентность продюсера:** установлены `acks=all` и `enable.idempotence=true`, добавлена обработка ошибок в `callback` метода `send()` (в логах фиксируются реальные подтверждённые `offset`).
2. **Идемпотентность консьюмера:** внедрена дедубликация по уникальному `eventId` через потокобезопасный `Set<UUID>` и ручной коммит оффсетов (`commitSync()`). Повторные события с тем же идентификатором игнорируются.
3. **Обработка битых сообщений (Dead Letter Queue):** разбор JSON обёрнут в `try-catch` — некорректные сообщения перенаправляются в топик **`transaction-events-dlq`**, а консьюмер продолжает штатную работу.

#### Лог демонстрации исправленной работы:
```text
2026-12-19T14:42:36.856+03:00  INFO 40480 --- [ad | producer-1] c.m.kafka.TransactionEventConsumer       : Битое сообщение успешно отправлено в transaction-events-dlq [partition=0, offset=0]
2026-12-19T14:43:13.786+03:00  INFO 40480 --- [ad | producer-1] c.m.kafka.TransactionEventProducer       : Событие перевода отправлено в топик transaction-events [partition=0, offset=11]
2026-12-19T14:43:13.792+03:00  INFO 40480 --- [ad | producer-1] c.m.kafka.TransactionEventProducer       : Событие перевода отправлено в топик transaction-events [partition=0, offset=12]
2026-12-19T14:43:13.833+03:00  INFO 40480 --- [pool-2-thread-1] c.m.kafka.TransactionEventConsumer       : Уведомление отправлено: eventId=dc0ae359-8d33-449f-b789-5735127d0889, from=1, to=2, amount=100
2026-12-19T14:43:13.839+03:00  WARN 40480 --- [pool-2-thread-1] c.m.kafka.TransactionEventConsumer       : Дубликат события пропущен: eventId=dc0ae359-8d33-449f-b789-5735127d0889
```
