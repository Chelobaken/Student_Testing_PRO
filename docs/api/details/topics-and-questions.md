# Темы и банк вопросов

Topic и Question API обслуживают наставнический банк вопросов, варианты ответа, matching пары и DOCX import.

## Endpoint'ы

| Метод | Маршрут | Назначение | Доступ | HTTP | Frontend |
|---|---|---|---|---:|---|
| `GET` | `/api/v1/topics` | Получить список ресурсов | MENTOR / ADMIN + questions.manage/ownership | `200` | `topics.api.js` |
| `GET` | `/api/v1/topics/{id}` | Получить ресурс по идентификатору | MENTOR / ADMIN + questions.manage/ownership | `200` | `topics.api.js` |
| `POST` | `/api/v1/topics` | Создать ресурс | MENTOR / ADMIN + questions.manage/ownership | `201` | `topics.api.js` |
| `PUT` | `/api/v1/topics/{id}` | Изменить ресурс | MENTOR / ADMIN + questions.manage/ownership | `200` | `topics.api.js` |
| `DELETE` | `/api/v1/topics/{id}` | Удалить ресурс | MENTOR / ADMIN + questions.manage/ownership | `204` | `topics.api.js` |
| `GET` | `/api/v1/questions` | Получить банк вопросов | MENTOR / ADMIN + questions.manage/ownership | `200` | `questions.api.js` |
| `GET` | `/api/v1/questions/{questionId}` | Получить ресурс по идентификатору | MENTOR / ADMIN + questions.manage/ownership | `200` | — |
| `GET` | `/api/v1/questions/{questionId}/options` | Получить варианты ответа вопроса | MENTOR / ADMIN + questions.manage/ownership | `200` | `questions.api.js` |
| `POST` | `/api/v1/questions/import` | Импортировать вопросы из DOCX | MENTOR / ADMIN + questions.manage/ownership | `200` | `questions.api.js` |
| `POST` | `/api/v1/questions` | Создать ресурс | MENTOR / ADMIN + questions.manage/ownership | `200` | `questions.api.js` |
| `PUT` | `/api/v1/questions/{questionId}` | Изменить ресурс | MENTOR / ADMIN + questions.manage/ownership | `200` | `questions.api.js` |
| `GET` | `/api/v1/questions/options/{optionId}` | Получить вариант ответа | MENTOR / ADMIN + questions.manage/ownership | `200` | `questions.api.js` |
| `POST` | `/api/v1/questions/{questionId}/options` | Добавить вариант ответа | MENTOR / ADMIN + questions.manage/ownership | `200` | `questions.api.js` |
| `PUT` | `/api/v1/questions/options/{optionId}` | Изменить вариант ответа | MENTOR / ADMIN + questions.manage/ownership | `200` | `questions.api.js` |
| `PUT` | `/api/v1/questions/{questionId}/active` | Изменить активность ресурса | MENTOR / ADMIN + questions.manage/ownership | `200` | `questions.api.js` |

## Topic request

```text
skillId
courseArticleId
skillMembershipId (required)
ordinal (>0)
name
description
```

`skillMembershipId` используется как основной mentor ownership context.

## Question request

```text
assessmentId
courseArticleId
topicId
type
question
points
ordinal
correctAnswer
matchingPairs[]
```

Question update дополнительно принимает `active`.

## Option request

```json
{ "text": "Ответ", "ordinal": 1, "correct": true }
```

Флаг `correct` присутствует только в management API и не передаётся в employee learning DTO.

## Matching

Для `type = 3` request может содержать пары `{ left, right, ordinal }`.

## DOCX import

```http
POST /api/v1/questions/import
Content-Type: multipart/form-data
```

Endpoint импортирует вопросы и варианты и возвращает количество импортированных объектов плюс созданные Question DTO.

## Удаление вопросов

Обычного DELETE Question в текущем API нет. Жизненный цикл управляется `PUT /questions/{id}/active`.
