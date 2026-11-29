# Ассессменты, правила отбора и назначения

Management API тестирования предназначен для наставников/администраторов. Он не должен использоваться сотрудником вместо Employee Learning API.

## Endpoint'ы

| Метод | Маршрут | Назначение | Доступ | HTTP | Frontend |
|---|---|---|---|---:|---|
| `GET` | `/api/v1/assessments` | Получить список ресурсов | MENTOR / ADMIN + tests.manage/ownership | `200` | `tests.api.js` |
| `GET` | `/api/v1/assessments/{id}` | Получить ресурс по идентификатору | MENTOR / ADMIN + tests.manage/ownership | `200` | — |
| `POST` | `/api/v1/assessments` | Создать ресурс | MENTOR / ADMIN + tests.manage/ownership | `200` | `tests.api.js` |
| `PUT` | `/api/v1/assessments/{id}` | Изменить ресурс | MENTOR / ADMIN + tests.manage/ownership | `200` | — |
| `DELETE` | `/api/v1/assessments/{id}` | Удалить ресурс | MENTOR / ADMIN + tests.manage/ownership | `204` | `tests.api.js` |
| `GET` | `/api/v1/assessments/{assessmentId}/selection-rules` | Получить правила отбора вопросов | MENTOR / ADMIN + tests.manage/ownership | `200` | — |
| `PUT` | `/api/v1/assessments/{assessmentId}/selection-rules` | Заменить правила отбора вопросов | MENTOR / ADMIN + tests.manage/ownership | `200` | — |
| `GET` | `/api/v1/assessments/assignments` | Получить учебные/тестовые назначения | MENTOR / ADMIN + tests.manage/ownership | `200` | — |
| `GET` | `/api/v1/assessments/assignments/{assignmentId}` | Получить назначение | MENTOR / ADMIN + tests.manage/ownership | `200` | — |
| `POST` | `/api/v1/assessments/{assessmentId}/assignments` | Создать назначение теста | MENTOR / ADMIN + tests.manage/ownership | `200` | `tests.api.js` |
| `PUT` | `/api/v1/assessments/assignments/{assignmentId}` | Изменить назначение | MENTOR / ADMIN + tests.manage/ownership | `200` | — |
| `PUT` | `/api/v1/assessments/assignments/{assignmentId}/status` | Изменить статус назначения | MENTOR / ADMIN + tests.manage/ownership | `200` | — |
| `GET` | `/api/v1/assessments/attempts` | Получить попытки тестов | MENTOR / ADMIN + tests.manage/ownership | `200` | — |
| `GET` | `/api/v1/assessments/attempts/{attemptId}` | Получить попытку | Administrative authority | `200` | — |
| `POST` | `/api/v1/assessments/assignments/{assignmentId}/attempts` | Начать или продолжить попытку ассессмента | Administrative authority | `200` | — |
| `GET` | `/api/v1/assessments/attempts/{attemptId}/responses` | Получить ответы попытки | Administrative authority | `200` | — |
| `POST` | `/api/v1/assessments/attempts/{attemptId}/responses` | Сохранить ответ попытки | Administrative authority | `200` | — |
| `GET` | `/api/v1/assessments/responses/{responseId}/selected-options` | Получить выбранные варианты ответа | Administrative authority | `200` | — |
| `POST` | `/api/v1/assessments/attempts/{attemptId}/complete` | Завершить попытку | Administrative authority | `200` | — |

## Test request

```json
{
  "title": "Ассессмент",
  "description": "...",
  "duration": "00:30:00",
  "attemptsAllowed": 2,
  "questionCount": 20,
  "selectionRules": []
}
```

`attemptsAllowed` и `questionCount` должны быть положительными.

## SelectionRule

Rule задаёт `courseArticleId` или `topicId`, общее количество вопросов и количество каждого типа. Набор правил можно полностью заменить через `PUT /assessments/{assessmentId}/selection-rules`.

## Assignment

```json
{
  "scope": 4,
  "courseVersionId": null,
  "courseArticleId": null,
  "mentoringAssignmentId": 15,
  "availableFromUtc": "2026-10-05T10:00:00Z",
  "availableUntilUtc": "2026-10-12T10:00:00Z",
  "status": 2
}
```

Assignment отделяет сам ассессмент от контекста, кому и когда он назначен.

## Low-level attempt API

Маршруты `/assessments/attempts/**`, `/assessments/responses/**` и `POST /assessments/assignments/{id}/attempts` защищены administrative authority. Это не employee API.

Employee должен начинать попытку только через:

```text
POST /public/learning/test-assignments/{assignmentId}/attempts/start
```

## Ownership

Mentor queries требуют skill/assessment ownership. Например список ассессментов для mentor без `skillId` отклоняется, а конкретные Test/Assignment операции проверяют принадлежность через `CurrentUserAccessService`.
