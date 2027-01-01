# Домашнее задание 5. CI/CD

[![CI](https://github.com/reenbe/gym-spring/actions/workflows/ci.yml/badge.svg?branch=main&event=push)](https://github.com/reenbe/gym-spring/actions/workflows/ci.yml?query=branch%3Amain+event%3Apush)

**ФИО:** Саргсян Альберт Каренович

**Группа:** Б9125-02.03.01сцт

**Предметная область:** Бэкенд-программирование

Сервис фитнес-клуба на Spring Boot. Пользователи ведут карточки клиентов, записываются на занятия и переносят записи. Администратор управляет расписанием и видит все карточки.

## Требования

- Для запуска готового JAR нужны Java 17 и PostgreSQL 18.
- Для локального запуска базы из [docker-compose.yml](docker-compose.yml) нужен Docker с Compose. По умолчанию база занимает порт 5432, приложение — 8080.
- Для сборки из исходников нужны JDK 17, Maven 3.9+ и работающий Docker для Testcontainers.

## Запуск из JAR

1. Откройте [запуски CI в main](https://github.com/reenbe/gym-spring/actions/workflows/ci.yml?query=branch%3Amain+event%3Apush) и выберите успешный запуск. В разделе **Artifacts** скачайте `gym-jar` и распакуйте `gym.jar` в папку с `docker-compose.yml`.
2. В этой папке запустите PostgreSQL и дождитесь сообщения `accepting connections`.

   ```bash
   docker compose up -d db
   docker compose exec db pg_isready -h 127.0.0.1 -U gym -d gym
   ```

3. В Bash задайте пароль администратора и запустите сервис. Flyway применит миграции автоматически.

   ```bash
   read -rs -p "Пароль admin: " GYM_ADMIN_PASSWORD
   export GYM_ADMIN_PASSWORD
   java -jar gym.jar
   ```

4. Во втором терминале проверьте доступность сервиса и вход через HTTP Basic. Для второго запроса curl попросит пароль.

   ```bash
   curl http://localhost:8080/ping
   curl -u admin http://localhost:8080/auth/me
   ```

   Первый запрос возвращает `{"message":"pong"}`, второй — профиль с ролью `ADMIN`.

Если PostgreSQL уже запущен, пропустите шаг 2 и перед запуском JAR задайте параметры подключения. У пользователя базы должны быть права на создание и изменение таблиц.

| Переменная | Значение по умолчанию |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/gym` |
| `DB_USER` | `gym` |
| `DB_PASSWORD` | `gym` |
| `GYM_ADMIN_PASSWORD` | Без пароля вход под логином `admin` отключён |

## Сборка и тесты

В корне проекта выполните `mvn clean verify`. Исполняемый файл появится в `target/gym.jar`. Для запуска используйте `java -jar target/gym.jar` с теми же настройками базы и администратора.

Команда `mvn test` выполняет только юнит-тесты без Spring и Docker. При `mvn verify` Testcontainers запускает отдельный PostgreSQL 18 на случайном порту. Flyway создаёт схему, а перед каждым интеграционным тестом очищаются данные и сбрасываются счётчики ID. Вручную создавать тестовую базу не нужно.

## GitHub Actions

[CI](.github/workflows/ci.yml) запускается при каждом push в `main`, а также при открытии, обновлении и повторном открытии pull request в `main`. GitHub Actions кеширует зависимости Maven по `pom.xml`.

На странице запуска в **Summary** видны результаты тестов. В **Artifacts** доступны следующие файлы.

| Артефакт | Содержимое | Когда доступен |
| --- | --- | --- |
| `test-reports` | XML и текстовые отчёты Surefire и Failsafe | После выполнения тестов, включая неудачные запуски |
| `gym-jar` | Исполняемый `gym.jar` | После успешной сборки и всех проверок |
