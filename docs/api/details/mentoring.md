# Нагрузка наставников и назначения

Mentoring API связывает mentor skill membership, команду, тип нагрузки, версию курса, enrollment сотрудников и назначения статей.

## Endpoint'ы

| Метод | Маршрут | Назначение | Доступ | HTTP | Frontend |
|---|---|---|---|---:|---|
| `GET` | `/api/v1/mentoring/load-types` | Получить типы нагрузки наставников | Authenticated + domain access checks | `200` | `mentoring.api.js` |
| `GET` | `/api/v1/mentoring/load-types/{loadTypeId}` | Получить тип нагрузки | Authenticated + domain access checks | `200` | — |
| `POST` | `/api/v1/mentoring/load-types` | Создать тип нагрузки | ADMIN-authority write | `200` | `mentoring.api.js` |
| `PUT` | `/api/v1/mentoring/load-types/{loadTypeId}` | Изменить тип нагрузки | ADMIN-authority write | `200` | `mentoring.api.js` |
| `GET` | `/api/v1/mentoring/skill-load-types` | Получить типы нагрузки membership навыка | Authenticated + domain access checks | `200` | `mentoring.api.js` |
| `POST` | `/api/v1/mentoring/skill-memberships/{skillMembershipId}/load-types` | Назначить тип нагрузки предметному membership | MENTOR / ADMIN + mentoring.manage/object access | `200` | `mentoring.api.js` |
| `PUT` | `/api/v1/mentoring/skill-load-types/{skillLoadTypeId}/status` | Изменить статус типа нагрузки membership | MENTOR / ADMIN + mentoring.manage/object access | `200` | — |
| `PUT` | `/api/v1/mentoring/skill-load-types/{skillLoadTypeId}` | Изменить связь типа нагрузки | MENTOR / ADMIN + mentoring.manage/object access | `200` | — |
| `GET` | `/api/v1/mentoring/assignments` | Получить учебные/тестовые назначения | Authenticated + domain access checks | `200` | `mentoring.api.js` |
| `GET` | `/api/v1/mentoring/assignments/{id}` | Получить назначение | Authenticated + domain access checks | `200` | `mentoring.api.js` |
| `POST` | `/api/v1/mentoring/assignments` | Создать учебное назначение | ADMIN-authority write | `200` | `mentoring.api.js` |
| `PUT` | `/api/v1/mentoring/assignments/{assignmentId}` | Изменить назначение | ADMIN-authority write | `200` | `mentoring.api.js` |
| `PUT` | `/api/v1/mentoring/assignments/{assignmentId}/status` | Изменить статус назначения | ADMIN-authority write | `200` | — |
| `GET` | `/api/v1/mentoring/enrollments` | Получить enrollment сотрудников | Authenticated + domain access checks | `200` | `mentoring.api.js` |
| `POST` | `/api/v1/mentoring/assignments/{assignmentId}/enrollments` | Добавить enrollment | MENTOR / ADMIN + mentoring.manage/object access | `200` | — |
| `PUT` | `/api/v1/mentoring/enrollments/{enrollmentId}/status` | Изменить статус enrollment | MENTOR / ADMIN + mentoring.manage/object access | `200` | — |
| `GET` | `/api/v1/mentoring/article-assignments` | Получить назначения статей | Authenticated + domain access checks | `200` | `mentoring.api.js` |
| `POST` | `/api/v1/mentoring/assignments/{assignmentId}/article-assignments` | Назначить статью | MENTOR / ADMIN + mentoring.manage/object access | `200` | `mentoring.api.js` |
| `PUT` | `/api/v1/mentoring/article-assignments/{articleAssignmentId}` | Изменить назначение статьи | MENTOR / ADMIN + mentoring.manage/object access | `200` | — |
| `PUT` | `/api/v1/mentoring/article-assignments/{articleAssignmentId}/status` | Изменить статус назначения статьи | MENTOR / ADMIN + mentoring.manage/object access | `200` | `mentoring.api.js` |
| `GET` | `/api/v1/mentoring/article-progress` | Получить прогресс статей | Authenticated + domain access checks | `200` | — |
| `POST` | `/api/v1/mentoring/article-assignments/{articleAssignmentId}/progress` | Обновить прогресс статьи | MENTOR / ADMIN + mentoring.manage/object access | `200` | — |

## MentoringAssignment request

```json
{
  "skillMembershipId": 12,
  "teamId": 4,
  "loadTypeId": 1,
  "courseVersionId": 8,
  "period": 1,
  "level": 2,
  "planYear": 2026,
  "hoursPerWeek": 2.0,
  "status": 1,
  "notes": "..."
}
```

Period ограничен `1..2`, `status` — `1..4`.

## Enrollment

```json
{
  "teamMembershipId": 55,
  "status": 1
}
```

Enrollment фиксирует участие конкретного team membership в mentoring assignment.

## ArticleAssignment

Поддерживает доступность/дедлайн, обязательность, минимальный прогресс и status. Response также содержит snapshot fields: courseVersion, team, mentor, period и org year.

## Progress

Progress request хранит процент, status/completionSource и опциональные position/timeSpent values.

## Access

Создание/изменение базовых mentoring assignments и load types относится к administrative authority. Часть article/enrollment операций разрешена mentor/admin с `mentoring.manage` и последующими object-level checks.
