# Employee Learning API

Безопасная API-поверхность, через которую сотрудник читает доступный контент, начинает/продолжает попытку и отправляет ассессмент. Несмотря на namespace `public`, endpoints требуют authentication.

## Endpoint'ы

| Метод | Маршрут | Назначение | Доступ | HTTP | Frontend |
|---|---|---|---|---:|---|
| `GET` | `/api/v1/public/learning/skills/{skillId}` | Получить доступный сотруднику навык | Authenticated + employee context | `200` | `learning.api.js` |
| `GET` | `/api/v1/public/learning/skills/{skillId}/articles` | Получить статьи навыка сотрудника | Authenticated + employee context | `200` | `learning.api.js` |
| `GET` | `/api/v1/public/learning/articles/{articleId}` | Получить статью сотрудника | Authenticated + employee context | `200` | `learning.api.js` |
| `GET` | `/api/v1/public/learning/articles/{articleId}/assessments` | Получить ассессменты статьи и их доступность | Authenticated + employee context | `200` | `learning.api.js` |
| `GET` | `/api/v1/public/learning/articles/{articleId}/materials` | Получить материалы статьи | Authenticated + employee context | `200` | `learning.api.js` |
| `GET` | `/api/v1/public/learning/articles/{articleId}/materials/{materialId}/download` | Скачать материал статьи | Authenticated + employee context | `200` | `learning.api.js` |
| `GET` | `/api/v1/public/learning/assessments/{assessmentId}` | Получить публичные метаданные ассессмента без старта попытки | Authenticated + employee context | `200` | — |
| `POST` | `/api/v1/public/learning/test-assignments/{assignmentId}/attempts/start` | Начать или продолжить попытку ассессмента | Authenticated + employee context | `200` | `learning.api.js` |
| `POST` | `/api/v1/public/learning/attempts/{attemptId}/submit` | Отправить и завершить попытку | Authenticated + employee context | `200` | `learning.api.js` |

## Получение ассессмента не расходует попытку

```http
GET /api/v1/public/learning/assessments/{assessmentId}
```

возвращает только metadata и не создаёт AssessmentAttempt.

## Start/resume

```http
POST /api/v1/public/learning/test-assignments/{assignmentId}/attempts/start
```

Backend проверяет assignment, enrollment, доступность, лимит попыток и наличие уже активной попытки. При существующей незавершённой попытке возвращается она же.

Ответ содержит:

```text
attemptId
assignmentId
test
questions[]
```

## Employee Question DTO

```json
{
  "id": 101,
  "type": 1,
  "text": "Вопрос",
  "question": "Вопрос",
  "points": 1,
  "ordinal": 1,
  "options": [
    { "id": 1, "text": "A", "ordinal": 1 }
  ],
  "matchingPrompts": [],
  "matchingOptions": []
}
```

Правильность option и management `correctAnswer` не выдаются сотруднику.

## Submit

```json
{
  "questionIds": [101, 102],
  "answers": [null, "текст"],
  "selectedOptionIds": [[1], []]
}
```

Массивы образуют позиционно связанный набор ответов.

Ответ содержит итоговый `score`, `correctCount`, `totalCount` и details.

## Дополнительное сокрытие данных

Employee result contract на backend уже скрывает чувствительные поля. Frontend дополнительно санитизирует result DTO перед передачей UI-компонентам.

## Контрактные дублирования

`PublicQuestionResponse` сейчас содержит одновременно `text` и `question` с одинаковым содержимым. `PublicSubmitDetailResponse.correctAnswer` присутствует в DTO, но backend передаёт `null`.
