# Обновление установки Student Testing до Skill Check PRO

Skill Check PRO — та же платформа, переименованная под корпоративное обучение. Функциональность не менялась;
изменились названия в интерфейсе, коде, REST API и базе данных.

## Соответствие терминов

| Было (учебная версия) | Стало (интерфейс) | Стало (код, API, БД) |
|---|---|---|
| Студент | Сотрудник | `Employee`, роль `EMPLOYEE` |
| Преподаватель | Наставник | `Mentor`, роль `MENTOR` |
| Преподавание, учебная нагрузка | Наставничество, нагрузка наставников | `Mentoring` |
| Группа | Команда | `Team` |
| Факультет | Департамент | `Department` |
| Предмет | Навык | `Skill` |
| Лекция | Статья | `Article` |
| Тест | Ассессмент | `Assessment` |
| Семестр / учебный год / курс обучения | Период / плановый год / уровень | `period` / `planYear` / `level` |
| Права `academic.manage`, `teaching.manage`, `tests.*`, `lectures.read` | — | `org.manage`, `mentoring.manage`, `assessments.*`, `articles.read` |

«Курс» оставлен: это стандартный термин корпоративных LMS. REST API переехал на новые пути
(`/api/v1/skills`, `/api/v1/teams`, `/api/v1/articles`, `/api/v1/assessments`, `/api/v1/mentoring` …) —
внешние интеграции со старыми путями нужно обновить. Веб-клиент и мобильное приложение уже обновлены.

## Что происходит с базой при первом запуске

При старте backend до Hibernate выполняется `backend/src/main/resources/db/rebrand-skill-check.sql`
(класс `LegacySchemaMigration`). Он переименовывает таблицы, колонки, индексы, ограничения и последовательности,
переводит роли `STUDENT`/`TEACHER` в `EMPLOYEE`/`MENTOR`, коды прав и типы нагрузки. Данные не копируются
и не удаляются. Скрипт идемпотентный: на новой или уже переведённой базе ничего не делает.

Переименование одностороннее: после него старая версия приложения с этой базой работать не будет.
Поэтому **перед первым запуском сделайте резервную копию** (см. [backup-considerations.md](./backup-considerations.md)):

```bash
docker exec skill-check-postgres pg_dump -U "$POSTGRES_USER" -Fc "$POSTGRES_DB" > before-skill-check.dump
```

Выданные до обновления JWT содержат старые роли — пользователям достаточно войти заново.

## Docker Compose

- Проект Compose и контейнеры называются `skill-check-*` (было `student-test-*`). Перед запуском новой версии
  остановите и удалите старые контейнеры: `docker compose -p student-test down` (без `-v`!).
- Тома закреплены за прежними именами (`student-test_postgres-data`, `student-test_lecture-uploads`,
  `student-test_ai-files`, `student-test_ollama-data`), поэтому база, загруженные файлы и модели сохраняются.
- Значения по умолчанию для новых установок: база и пользователь `skill_check`. Если в `.env` заданы
  `POSTGRES_DB`/`POSTGRES_USER`, используются они.

## Переименованные переменные окружения

| Было | Стало |
|---|---|
| `APP_AI_ENGINE_LECTURE_SCAN` | `APP_AI_ENGINE_ARTICLE_SCAN` |
| `APP_AI_MODEL_LECTURE` | `APP_AI_MODEL_ARTICLE` |
| `APP_STORAGE_LECTURE_MATERIALS_DIR` | `APP_STORAGE_ARTICLE_MATERIALS_DIR` |

Старые имена больше не читаются — переименуйте их в `.env`, иначе применятся значения по умолчанию.

## Мобильное приложение

Идентификатор Android-приложения сменился на `org.santayn.skillcheck.mobile`, поэтому оно ставится рядом со старым,
а не поверх него. Сохранённая тема оформления сбрасывается на «Бизнес» (бывший «Политех»).
