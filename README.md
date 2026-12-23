# Домашнее задание 4. Управление доступом

**ФИО:** Саргсян Альберт Каренович

**Группа:** Б9125-02.03.01сцт

**Предметная область:** Бэкенд-программирование

## Запуск

Нужны JDK 17 или новее, Maven и Docker с Compose. Команды выполняются из корня проекта.

```bash
docker compose up -d db
docker compose exec db pg_isready -U gym -d gym
export GYM_ADMIN_PASSWORD="$(openssl rand -hex 24)"
mvn spring-boot:run
```

Администратор входит с логином `admin`. Пароль задаётся при каждом запуске через
`GYM_ADMIN_PASSWORD`. Без этой переменной вход администратора отключён.
Для запуска в IntelliJ IDEA задайте переменную в конфигурации запуска `GymApplication`.
Не сохраняйте пароль в репозитории. Для подключения к другой базе задайте
`DB_URL`, `DB_USER`, `DB_PASSWORD`. По умолчанию используется PostgreSQL 18 на
`localhost:5432`, база и пользователь `gym`.

## Модель доступа

Аккаунт может вести несколько карточек клиентов. Каждая карточка принадлежит создавшему
её аккаунту. Запись на занятие принадлежит владельцу карточки. Расписание и количество
свободных мест общие. Имена, номера карточек и посещения других пользователей скрыты.

| Операция | Гость | USER | ADMIN |
| --- | --- | --- | --- |
| Проверка сервиса и регистрация | Да | Да | Да |
| Просмотр расписания | Нет | Да | Да |
| Создание, изменение и удаление занятий | Нет | Нет | Да |
| Работа с карточками, запись, отмена и перевод | Нет | Свои | Все |
| Просмотр участников занятия | Нет | Свои | Все |

Flyway применяет V3 поверх V1 и V2. Старые карточки закрепляются за `admin`.
Идентификаторы, абонементы, посещения, залы и записи сохраняются. У администратора
остаются все операции над этими карточками. Новая регистрация не даёт прав на старые данные.

## HTTP API

`GET /ping` и `POST /auth/register` открыты. В логине допустимы 3–50 латинских букв,
цифр и знаков подчёркивания. Регистр не учитывается. Пароль от 8 символов до 72 байт
UTF-8 хранится для пользователей в виде хеша BCrypt. Регистрация всегда создаёт USER.
Для входа отправляйте HTTP Basic с каждым запросом. Вне локальной машины используйте HTTPS.
Для POST и PUT задавайте `Content-Type: application/json`.

```bash
curl -i -H 'Content-Type: application/json' -d '{"login":"alice","password":"example-pass"}' http://localhost:8080/auth/register
curl -i -u alice:example-pass http://localhost:8080/auth/me
curl -i -u alice:example-pass -H 'Content-Type: application/json' -d '{"name":"Alice","type":"SILVER","age":25}' http://localhost:8080/members
```

| Метод и путь | Назначение |
| --- | --- |
| GET, POST /members | Список с фильтрами type, name, canBook или создание карточки |
| GET, PUT, DELETE /members/{id} | Просмотр, изменение или удаление карточки |
| GET /members/{id}/sessions | Занятия клиента |
| POST /members/{id}/transfer | Перевод по fromSessionId и toSessionId |
| GET, POST /sessions | Список с фильтрами name, hasFreePlaces или создание занятия |
| GET, PUT, DELETE /sessions/{id} | Просмотр, изменение или удаление занятия |
| GET /sessions/{id}/members | Доступные пользователю участники |
| POST /sessions/{id}/book, /sessions/{id}/cancel | Запись или отмена по memberId |

Без авторизации сервер возвращает 401, при недостаточной роли 403.
Чужая карточка возвращает 404, как и отсутствующая. Конфликт логина или нарушение
правил записи возвращает 409. Изменения выполняются в транзакции. При переводе
занятия блокируются по возрастанию ID, затем блокируется карточка клиента.

## Проверка

```bash
mvn test
# Один раз создайте отдельную пустую тестовую БД
docker compose exec db createdb -U gym gym_test
mvn verify
```

Юнит-тесты работают без Spring и БД. Интеграционные тесты используют PostgreSQL 18,
проверяют миграции, транзакции и HTTP API. Они очищают тестовые таблицы.
Переменные `GYM_TEST_DB_URL`, `GYM_TEST_DB_USER`, `GYM_TEST_DB_PASSWORD` должны
указывать только на отдельную тестовую базу.

Для проверки через curl соберите приложение командой `mvn verify`, затем запустите
в Bash на отдельной пустой базе. Нужны curl, OpenSSL и Python 3.

```bash
docker compose exec db createdb -U gym gym_curl
export GYM_ADMIN_PASSWORD="$(openssl rand -hex 24)"
export BASE=http://127.0.0.1:8081
DB_URL=jdbc:postgresql://localhost:5432/gym_curl java -jar target/gym-0.0.1-SNAPSHOT.jar --server.port=8081 &
server=$!
# Дождитесь сообщения Started GymApplication
GYM_EMPTY_DB=yes ./requests.sh
./access-requests.sh
kill "$server"
```

`requests.sh` проверяет прежние операции от администратора с фиксированными ID.
Запускайте его первым и только на пустой базе. `access-requests.sh` проверяет гостя,
двух пользователей и администратора, включая отказы. Он получает ID из ответов,
удаляет созданные карточки и занятия и оставляет две тестовые учётные записи.
