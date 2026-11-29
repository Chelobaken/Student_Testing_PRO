# Статьи и материалы

Article API управляет метаданными статьи, связями с ассессментами и файлами учебных материалов.

## Endpoint'ы

| Метод | Маршрут | Назначение | Доступ | HTTP | Frontend |
|---|---|---|---|---:|---|
| `GET` | `/api/v1/articles` | Получить список ресурсов | MENTOR / ADMIN + courses.manage/ownership | `200` | `articles.api.js` |
| `GET` | `/api/v1/articles/{id}` | Получить ресурс по идентификатору | MENTOR / ADMIN + courses.manage/ownership | `200` | — |
| `POST` | `/api/v1/articles` | Создать ресурс | MENTOR / ADMIN + courses.manage/ownership | `200` | `articles.api.js` |
| `PUT` | `/api/v1/articles/{id}` | Изменить ресурс | MENTOR / ADMIN + courses.manage/ownership | `200` | `articles.api.js` |
| `PUT` | `/api/v1/articles/{id}/linked-test` | Изменить legacy-связь статьи с ассессментом | MENTOR / ADMIN + courses.manage/ownership | `200` | — |
| `DELETE` | `/api/v1/articles/{id}` | Удалить ресурс | MENTOR / ADMIN + courses.manage/ownership | `204` | `articles.api.js` |
| `GET` | `/api/v1/articles/{id}/assessments` | Получить ассессменты, связанные со статьёй | MENTOR / ADMIN + courses.manage/ownership | `200` | `articles.api.js` |
| `PUT` | `/api/v1/articles/{id}/assessments` | Заменить набор связанных ассессментов | MENTOR / ADMIN + courses.manage/ownership | `200` | `articles.api.js` |
| `GET` | `/api/v1/articles/{articleId}/materials` | Получить материалы статьи | MENTOR / ADMIN + courses.manage/ownership | `200` | `articles.api.js` |
| `POST` | `/api/v1/articles/{articleId}/materials` | Загрузить материалы статьи | MENTOR / ADMIN + courses.manage/ownership | `200` | `articles.api.js` |
| `DELETE` | `/api/v1/articles/{articleId}/materials/{materialId}` | Удалить материал статьи | MENTOR / ADMIN + courses.manage/ownership | `204` | `articles.api.js` |
| `GET` | `/api/v1/articles/{articleId}/materials/{materialId}/download` | Скачать материал статьи | MENTOR / ADMIN + courses.manage/ownership | `200` | `articles.api.js` |

## Article request

```text
skillId
skillMembershipId
courseVersionId
ordinal
title
description
contentFolderKey
linkedAssessmentId
publicVisible
```

Для наставника backend требует owned placement: обычно `skillMembershipId` или `courseVersionId`. Простого произвольного `skillId` недостаточно.

## Связи с ассессментами

Существуют два механизма:

- legacy поле `linkedAssessmentId` и `PUT /articles/{id}/linked-test`;
- множественная связь через `GET/PUT /articles/{id}/assessments`.

Новая клиентская логика использует множественную связь, но legacy контракт пока сохранён.

## Материалы

Upload использует `multipart/form-data`, field `files`. Download возвращает binary body с `Content-Disposition: attachment`. Метаданные ответа включают `fileName`, `contentType`, `sizeBytes`, `uploadedAtUtc`.
