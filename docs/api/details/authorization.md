# Авторизация API

## Два уровня контроля доступа

Backend использует два слоя:

```text
SecurityConfig
→ проверка роли / authority для namespace и HTTP method

CurrentUserAccessService / controller checks
→ проверка принадлежности конкретного Skill, Test, Article, CourseVersion и т. п.
```

Наличие роли `MENTOR` или permission `tests.manage` не означает автоматический доступ ко всем тестам системы.

## Основные authorities

Используются как роли (`ROLE_ADMIN`, `ROLE_MENTOR`) так и permissions (`users.read`, `org.manage`, `tests.manage`, `questions.manage`, `courses.manage`, `mentoring.manage`). SecurityConfig принимает некоторые имена и в uppercase-варианте для совместимости.

## Крупные зоны доступа

| Namespace | Request-level правило |
|---|---|
| `/status/**` | anonymous |
| `/auth/login`, `/register`, `/refresh` | anonymous |
| `/public/learning/**` | authenticated |
| `/admin/database-backups/**` | strict ADMIN |
| `/roles/**` | ADMIN или `roles.manage` |
| `/questions/**`, `/topics/**` | mentor/admin или `questions.manage` |
| `/assessments/**` | mentor/admin или `tests.manage`; low-level attempts дополнительно ограничены administrative authority |
| `/courses/**`, `/articles/**` | mentor/admin или `courses.manage` |
| `/results/mentor/**` | mentor/admin или `tests.manage` |
| `/results/employee/**` | authenticated, затем own-data checks |
| org write | ADMIN или `org.manage` |
| membership write | administrative authority |

## Object-level ownership

Примеры дополнительных проверок:

- наставник должен владеть предметным membership/контекстом;
- ассессмент должен принадлежать текущему наставнику;
- статья/версия курса должна относиться к доступному наставнику контексту;
- employee result API ограничивает данные текущим `Person` пользователя;
- employee learning API проверяет enrollment/назначение и доступность контента.

## Важный нюанс `ADMIN_AUTHORITIES`

В команду administrative authorities включён `roles.manage`, поэтому на request-matcher уровне этот permission открывает несколько endpoint-классов шире, чем можно ожидать по названию. Object-level проверки местами дополнительно сужают доступ, но семантику `roles.manage` стоит пересмотреть при будущем hardening.
