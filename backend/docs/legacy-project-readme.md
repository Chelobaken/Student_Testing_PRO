# Skill Check PRO

Spring Boot приложение для платформы тестирования сотрудников. Проект использует новую модель данных из папки `AssessmentPlatformBackend`, но основной запускаемый код находится в `src`.

Приложение включает REST API, статический HTML/JS фронтенд, JWT-аутентификацию, управление учебной структурой, курсами, статьями, ассессментами, вопросами, попытками и результатами.

## Текущий статус

Основной код Java адаптирован под новую схему БД `AssessmentPlatformBackend`:

- пользователи работают через `Users`, `People`, `Roles`, `Permissions`;
- сотрудники и наставники представлены через `Person` и membership-таблицы;
- курсы построены через `CourseTemplates`, `CourseVersions`, `CourseArticles`;
- тесты используют `Tests`, `AssessmentQuestions`, `QuestionOptions`, `AssessmentAssignments`, `AssessmentAttempts`, `QuestionResponses`, `SelectedOptions`;
- вопросы можно импортировать из Word `.docx`;
- вопросы в попытку подставляются случайно;
- для ассессмента можно настроить несколько тематик вопросов по статьям и лимиты по типам вопросов;
- боковая навигация подключается централизованно через `src/main/resources/static/js/api.js`.

## Стек

- Java 17+
- Spring Boot 3.4.3
- Spring Security + JWT
- Spring Data JPA / Hibernate
- PostgreSQL
- Maven Wrapper
- Apache POI для импорта `.docx`
- Статический frontend: HTML, CSS, JavaScript

## Структура проекта

```text
.
├── src/
│   ├── main/
│   │   ├── java/org/santayn/skillcheck/
│   │   │   ├── config/               # конфигурация, seed-данные, naming strategy
│   │   │   ├── controller/           # редиректы страниц
│   │   │   ├── models/               # JPA модели новой схемы
│   │   │   ├── repository/           # Spring Data репозитории
│   │   │   ├── security/             # JWT, SecurityConfig, password hashers
│   │   │   ├── service/              # бизнес-логика
│   │   │   └── web/controller/rest/  # REST API
│   │   └── resources/
│   │       ├── static/               # HTML/CSS/JS страницы
│   │       ├── application.yml       # локальная конфигурация Spring Boot
│   │       └── schema.sql            # совместимые SQL-добавления поверх новой БД
│   └── test/                         # JUnit тесты
├── AssessmentPlatformBackend/              # .NET backend, источник новой модели БД
├── docs/                             # заметки по миграции
├── mvnw / mvnw.cmd                   # Maven Wrapper
└── pom.xml
```

## Требования

Перед запуском должны быть установлены:

- JDK 17 или новее;
- PostgreSQL;
- доступ к базе данных `Test`;
- Maven ставить отдельно не нужно, используется `mvnw.cmd`;
- опционально .NET SDK, если нужно поднять схему БД через миграции `AssessmentPlatformBackend`;
- опционально Docker Desktop / Docker Engine + Docker Compose, если приложение нужно запускать в контейнерах.

Проверка Java:

```powershell
java -version
```

Проверка PostgreSQL:

```powershell
psql --version
```

## База данных

Java-приложение работает с новой схемой БД и запускается с:

```yaml
spring:
  jpa:
    hibernate:
      ddl-auto: validate
```

Это значит:

- Hibernate не создает основную схему автоматически;
- таблицы новой платформы должны уже существовать;
- если таблиц нет, приложение упадет на старте с ошибкой validation;
- `schema.sql` добавляет только совместимые расширения, которые нужны текущей Java-версии.

Текущие настройки подключения находятся в `src/main/resources/application.yml`:

```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/Test
    username: postgres
    password: ${SPRING_DATASOURCE_PASSWORD}
server:
  port: 8080
```

Если у вас другой пароль, порт или имя базы, измените `application.yml`.

### Создание базы

Если базы еще нет:

```sql
CREATE DATABASE "Test";
```

Через `psql`:

```powershell
psql -U postgres -c "CREATE DATABASE ""Test"";"
```

### Создание основной схемы

Основная схема берется из `AssessmentPlatformBackend`. Варианты:

1. Использовать уже готовую базу, созданную .NET-проектом.
2. Применить EF Core миграции из `AssessmentPlatformBackend`.

Пример через .NET:

```powershell
cd AssessmentPlatformBackend
dotnet restore
dotnet ef database update
cd ..
```

В `AssessmentPlatformBackend/appsettings.Development.json` подключение по умолчанию:

```json
"DefaultConnection": "Host=localhost;Port=5432;Database=Test;Username=postgres;Password=1234"
```

Если пароль отличается, обновите connection string перед применением миграций.

### Что добавляет Java `schema.sql`

При запуске Spring Boot выполняется `src/main/resources/schema.sql`. Сейчас он добавляет:

- расширение `citext`;
- колонку `"CourseArticleId"` в `"AssessmentQuestions"`;
- таблицу `"AssessmentQuestionSelectionRules"` для правил выбора вопросов по тематикам;
- индексы для новых связей.

Скрипт идемпотентный: повторный запуск не должен ломать базу.

## Сборка и запуск

Все команды ниже рассчитаны на Windows PowerShell из корня проекта.

Установить зависимости и прогнать ассессменты:

```powershell
.\mvnw.cmd test
```

Запустить приложение:

```powershell
.\mvnw.cmd spring-boot:run
```

По умолчанию приложение поднимается на:

```text
http://localhost:8080
```

Открыть страницу входа:

```text
http://localhost:8080/login.html
```

Запуск на другом порту:

```powershell
.\mvnw.cmd "-Dspring-boot.run.arguments=--server.port=8082" spring-boot:run
```

Быстрый smoke-start без тестов:

```powershell
.\mvnw.cmd -DskipTests "-Dspring-boot.run.arguments=--server.port=8082" spring-boot:start spring-boot:stop
```

### Docker

В репозитории есть готовый `docker-compose.yml`, который поднимает:

- `postgres` с базой `Test`;
- `db-migrator`, который применяет EF Core миграции из `AssessmentPlatformBackend`;
- `app`, который собирает и запускает Spring Boot backend.

Запуск всего стека:

```powershell
docker compose up --build
```

После запуска будут доступны:

```text
http://localhost:8080
http://localhost:8080/login.html
http://localhost:8080/swagger-ui.html
```

Остановить стек:

```powershell
docker compose down
```

Остановить стек и удалить volume базы данных:

```powershell
docker compose down -v
```

## Seed-данные

В проекте есть `DataLoader`, который создаёт базовые роли, permissions, тестовых пользователей и демо-корпоративную структуру под текущую модель. По умолчанию он включён:

```yaml
app:
  data-loader:
    enabled: true
```

При необходимости его можно отключить:

```yaml
app:
  data-loader:
    enabled: false
```

Или через переменную окружения:

```powershell
$env:APP_DATA_LOADER_ENABLED='false'
```

Loader создаёт пользователей, если их ещё нет:

| Логин | Пароль | Роль |
| --- | --- | --- |
| `employee` | `employee1` | `EMPLOYEE` |
| `employee2` | `employee2` | `EMPLOYEE` |
| `mentor` | `mentor1` | `MENTOR` |
| `mentor2` | `mentor2` | `MENTOR` |
| `admin` | `admin123` | `ADMIN` |

Также он поднимает минимальные справочники и связи для новой схемы:

- департаменты `ИТ-департамент`, `Департамент клиентского сервиса`, `Операционный департамент`;
- команды `IT-DEV`, `IT-DATA`, `CX-SUPPORT`, `OPS-HR`;
- навыки `Информационная безопасность`, `SQL и анализ данных`, `Клиентский сервис`;
- привязку навыков к департаменту;
- привязку наставников к навыкам;
- привязку сотрудников к командам;
- базовый тип нагрузки `Основная нагрузка`.

При этом сам шаблон нагрузки и назначения команд наставникам loader не создаёт. Их предполагается заводить вручную через админскую страницу.

## Основные страницы

| Страница | Назначение |
| --- | --- |
| `/login.html` | вход |
| `/register.html` | регистрация |
| `/main.html` | главная страница |
| `/profile.html` | личный кабинет |
| `/skills.html` | список навыков |
| `/articles.html` | статьи |
| `/article-details.html` | детали статьи и доступные ассессменты |
| `/test.html` | прохождение ассессмента |
| `/create-test.html` | создание ассессмента и назначения |
| `/questions-page.html` | вопросы ассессмента, варианты, импорт Word |
| `/result-list.html` | результаты ассессментов |
| `/users.html` | управление ролями пользователей |
| `/teams.html` | команды |
| `/manage_employees.html` | управление сотрудниками |
| `/manage-mentors.html` | нагрузка наставников |
| `/manage-articles-skill.html` | управление статьями |
| `/manage-topics-skill.html` | управление курсами |

Также есть редиректы старых URL в `PageRedirectController`, например `/kubstuTest`, `/kubstuTest/subjects`, `/kubstuTest/results` (из исходного учебного проекта).

## Аутентификация

Frontend хранит access token в `localStorage`:

```text
skill-check.access-token
```

Общий JS-клиент находится в:

```text
src/main/resources/static/js/api.js
```

Он:

- добавляет `Authorization: Bearer ...` к API-запросам;
- управляет текущим пользователем;
- скрывает/показывает mentor/admin пункты меню;
- автоматически добавляет боковую панель на страницы без статического sidebar;
- привязывает кнопку выхода.

## Основные API-команды

Все основные endpoints доступны с двумя префиксами:

```text
/api/v1/...
```

Ключевые команды:

| API | Назначение |
| --- | --- |
| `/api/v1/auth/*` | login, register, refresh, текущий пользователь |
| `/api/v1/users/*` | пользователи, роли, permissions, people |
| `/api/v1/roles/*` | роли и permissions |
| `/api/v1/departments/*` | департаменты |
| `/api/v1/teams/*` | команды |
| `/api/v1/skills/*` | навыки |
| `/api/v1/memberships/*` | memberships департаментов, команд, навыков |
| `/api/v1/courses/*` | шаблоны курсов и версии |
| `/api/v1/articles/*` | статьи курса |
| `/api/v1/mentoring/*` | нагрузка наставников и enrollments |
| `/api/v1/assessments/*` | ассессменты, назначения, попытки, правила выборки |
| `/api/v1/questions/*` | вопросы, варианты, импорт Word |
| `/api/v1/public/learning/*` | публичное чтение навыков, статей и прохождение ассессментов |
| `/api/v1/results/*` | результаты |

## Swagger / OpenAPI

В проект добавлен `springdoc-openapi-starter-webmvc-ui`.

После запуска приложения Swagger UI доступен по адресу:

```text
http://localhost:8080/swagger-ui.html
```

OpenAPI JSON:

```text
http://localhost:8080/v3/api-docs
```

OpenAPI YAML:

```text
http://localhost:8080/v3/api-docs.yaml
```

Документация ограничена REST-контроллерами из пакета:

```text
org.santayn.skillcheck.web.controller.rest
```

В Swagger добавлена схема авторизации `bearerAuth`. Для защищенных API:

1. Выполните вход через `/api/v1/auth/login`.
2. Скопируйте `accessToken`.
3. Нажмите `Authorize` в Swagger UI.
4. Вставьте токен в формате:

```text
Bearer <accessToken>
```

## Создание ассессмента с несколькими тематиками

Страница:

```text
/create-test.html
```

Общий процесс:

1. Выберите навык.
2. Выберите курс.
3. Выберите версию курса.
4. Выберите статью, к которой будет назначен ассессмент.
5. Заполните название, описание, попытки и период доступности.
6. В блоке `Тематики вопросов` добавьте одну или несколько статей.
7. Для каждой тематики задайте:
   - `Всего вопросов`;
   - `Текстовых`;
   - `С одним вариантом`;
   - `С несколькими вариантами`.
8. Создайте ассессмент.
9. Перейдите к вопросам и добавьте или импортируйте вопросы по выбранным тематикам.

Внутри API правила хранятся в таблице:

```text
AssessmentQuestionSelectionRules
```

Поля правила:

| Поле | Значение |
| --- | --- |
| `AssessmentId` | ассессмент |
| `CourseArticleId` | статья-тематика |
| `QuestionCount` | сколько всего вопросов взять из этой тематики |
| `TextQuestionCount` | сколько обязательно текстовых вопросов |
| `SingleAnswerQuestionCount` | сколько обязательно вопросов с одним вариантом |
| `MultipleAnswerQuestionCount` | сколько обязательно вопросов с несколькими вариантами |
| `Ordinal` | порядок правила |

Важно:

- сумма трех счетчиков по типам не может быть больше `QuestionCount`;
- если по тематике не хватает активных вопросов нужного типа, старт попытки вернет ошибку;
- если обязательных типов меньше, чем `QuestionCount`, оставшиеся вопросы добираются случайно из этой же тематики;
- если у теста нет правил, работает старый режим: случайный выбор из всех активных вопросов теста по `Tests.QuestionCount`.

## Добавление вопросов

Страница:

```text
/questions-page.html
```

Для ассессментов с правилами тематик нужно выбирать тематику вопроса. Она соответствует статьи курса и сохраняется в:

```text
AssessmentQuestions.CourseArticleId
```

Типы вопросов:

| Значение | Тип |
| --- | --- |
| `1` | текстовый ответ |
| `2` | один вариант |
| `3` | несколько вариантов |

Для вариантов ответа используется таблица:

```text
QuestionOptions
```

## Импорт вопросов из Word

Импорт находится на странице:

```text
/questions-page.html
```

API:

```http
POST /api/v1/questions/import?assessmentId={id}&courseArticleId={articleId}
```

Файл должен быть `.docx`.

Поддерживаемый формат:

```text
Что такое JVM?
A) Java Virtual Machine *
B) Java Visual Machine
C) Java Version Manager

Какой оператор используется для наследования в Java?
A) extends *
B) implements
C) inherits
```

Также поддерживаются:

- варианты `A)`, `Б)`, `1)`;
- отметка правильного варианта через `*` или `+`;
- строка вида `Ответ: A, C`;
- вопросы, разделенные пустой строкой.

При импорте для ассессмента с правилами обязательно выберите тематику. Иначе вопросы не попадут в нужный тематический пул.

## Прохождение ассессмента

Обычно сотрудник открывает ассессмент из деталей статьи:

```text
/article-details.html
```

Ссылка ведет на:

```text
/test.html?assessmentId={assessmentId}&assignmentId={assignmentId}
```

При старте попытки:

1. Проверяется доступность назначения.
2. Проверяется лимит попыток.
3. Если есть незавершенная попытка, она возобновляется.
4. Если попытка новая, вопросы выбираются случайно.
5. Если у ассессмента есть правила тематик, выбор идет по этим правилам.
6. Для выбранных вопросов создаются пустые `QuestionResponses`.

После отправки ответов попытка закрывается, баллы считаются автоматически для текстовых и вариантных вопросов.

## Навигация

Боковая панель управляется централизованно в:

```text
src/main/resources/static/js/api.js
```

Если страница не содержит `.sidebar`, общий JS добавляет его автоматически. Если страница содержит старый статический sidebar, общий JS приводит его к единому списку пунктов.

Страницы входа и регистрации исключены из автодобавления sidebar.

## Ассессменты

Запуск всех ассессментов:

```powershell
.\mvnw.cmd test
```

Сейчас тестовый набор проверяет:

- старт Spring context;
- совместимость password hasher;
- парсер импорта `.docx`;
- отсутствие старых frontend API-вызовов;
- наличие общего sidebar script;
- наличие workflow тематик вопросов в статических страницах и схеме.

Быстрая компиляция без ассессментов:

```powershell
.\mvnw.cmd -DskipTests test
```

Проверка синтаксиса общего JS:

```powershell
node --check src/main/resources/static/js/api.js
```

Проверка inline script в страницах:

```powershell
node -e "const fs=require('fs'); for (const f of ['src/main/resources/static/create-test.html','src/main/resources/static/questions-page.html']) { const html=fs.readFileSync(f,'utf8'); let i=0; for (const match of html.matchAll(/<script>([\s\S]*?)<\/script>/g)) { new Function(match[1]); i++; } console.log(f + ': ' + i + ' inline scripts ok'); }"
```

## Частые проблемы

### Приложение падает на Hibernate validation

Причина: база не содержит таблицы новой схемы.

Что сделать:

1. Проверьте, что подключение идет к правильной базе `Test`.
2. Примените миграции `AssessmentPlatformBackend`.
3. Проверьте регистр имен таблиц. Новая схема использует quoted identifiers: `"Users"`, `"Tests"`, `"AssessmentQuestions"`.

### Ошибка подключения к PostgreSQL

Проверьте:

- запущен ли PostgreSQL;
- совпадает ли порт;
- существует ли база `Test`;
- верны ли `username` и `password` в `application.yml`.

### 401 Unauthorized

Причина: нет JWT токена или токен устарел.

Что сделать:

1. Выйдите из системы.
2. Зайдите снова через `/login.html`.
3. Если пользователь создан вручную, проверьте `Users.IsActive`.

### 403 Forbidden

Причина: у пользователя нет роли или permission.

Для административных страниц обычно нужны `ADMIN` или соответствующие permissions. Для наставнических страниц нужны `MENTOR`/`ADMIN` и membership-записи.

### Ассессмент не стартует: не хватает вопросов

Если у ассессмента настроены тематики, проверьте:

- у вопросов заполнен `CourseArticleId`;
- вопросы активны;
- тип вопроса соответствует лимитам правила;
- по каждой тематике достаточно вопросов.

Например, если правило требует `SingleAnswerQuestionCount = 3`, то в этой тематике должно быть минимум 3 активных вопроса типа `2`.

### Импорт Word прошел, но вопросы не попадают в ассессмент

Для ассессментов с тематиками при импорте нужно выбрать тематику. Иначе вопрос будет без `CourseArticleId` и не попадет в тематическую выборку.

## Полезные команды

Статус Git:

```powershell
git status --short
```

Список HTML страниц:

```powershell
Get-ChildItem -Path 'src/main/resources/static' -Filter '*.html' | Select-Object Name
```

Поиск старых API-вызовов:

```powershell
Select-String -Path 'src/main/resources/static/*.html','src/main/resources/static/js/*.js' -Pattern '/public/tests|/mentor-results|/legacy'
```

Запуск на временном порту:

```powershell
.\mvnw.cmd "-Dspring-boot.run.arguments=--server.port=8082" spring-boot:run
```

## Разработка

Рекомендуемый порядок работы:

1. Перед изменениями проверить состояние:

```powershell
git status --short
```

2. Запустить ассессменты:

```powershell
.\mvnw.cmd test
```

3. Вносить изменения вертикальным срезом: модель, репозиторий, сервис, контроллер, frontend.

4. После изменений проверить:

```powershell
.\mvnw.cmd test
.\mvnw.cmd -DskipTests "-Dspring-boot.run.arguments=--server.port=8082" spring-boot:start spring-boot:stop
```

5. Для frontend-правок дополнительно проверить JS:

```powershell
node --check src/main/resources/static/js/api.js
```

## Дополнительная документация

Заметки по миграции на новую модель:

```text
docs/migration-to-test-platform-backend.md
```

Источник новой схемы и поведения:

```text
AssessmentPlatformBackend
```
