# Контракт frontend ↔ backend

## Результат статической сверки

| Метрика | Значение |
|---|---:|
| HTTP-вызовов в `frontend/src/api` | 114 |
| Сопоставлено с backend | 114 |
| Клиентских маршрутов без backend | 0 |
| Backend endpoint'ов без прямого frontend wrapper | 45 |

Таким образом, все текущие frontend API calls имеют соответствующий Spring route.

## API-модули frontend

Frontend централизует HTTP-доступ в `src/api/`: `auth`, `users`, `roles`, `departments`, `teams`, `skills`, `memberships`, `courses`, `articles`, `mentoring`, `topics`, `questions`, `tests`, `learning`, `results`, `databaseBackups`.

`http.js` отвечает за base URL, Bearer token, preflight refresh, response retry и нормализацию ошибок.

## Backend endpoint'ы без прямого wrapper текущего frontend

- `GET /api/v1/courses/templates/{templateId}` — Получить шаблон курса
- `GET /api/v1/courses/versions/{versionId}` — Получить версию курса
- `GET /api/v1/articles/{id}` — Получить ресурс по идентификатору
- `PUT /api/v1/articles/{id}/linked-test` — Изменить legacy-связь статьи с ассессментом
- `GET /api/v1/status` — Проверить состояние backend
- `GET /api/v1/status/readiness` — Проверить готовность backend и БД
- `GET /api/v1/memberships/departments` — Получить membership департаментов
- `GET /api/v1/memberships/departments/{departmentId}` — Получить участников департамента
- `GET /api/v1/memberships/departments/memberships/{membershipId}` — Получить membership департамента
- `POST /api/v1/memberships/departments/{departmentId}` — Добавить человека на департамент
- `PUT /api/v1/memberships/departments/memberships/{membershipId}/status` — Изменить статус membership департамента
- `PUT /api/v1/memberships/departments/memberships/{membershipId}` — Изменить membership департамента
- `GET /api/v1/memberships/teams/{teamId}` — Получить membership учебных команд
- `GET /api/v1/memberships/teams/memberships/{membershipId}` — Получить membership команды
- `PUT /api/v1/memberships/teams/memberships/{membershipId}` — Изменить membership команды
- `GET /api/v1/memberships/skills/{skillId}` — Получить участников навыка
- `GET /api/v1/public/learning/assessments/{assessmentId}` — Получить публичные метаданные ассессмента без старта попытки
- `GET /api/v1/questions/{questionId}` — Получить ресурс по идентификатору
- `GET /api/v1/skills/{id}/departments` — Получить связанные департаменты
- `GET /api/v1/mentoring/load-types/{loadTypeId}` — Получить тип нагрузки
- `PUT /api/v1/mentoring/skill-load-types/{skillLoadTypeId}/status` — Изменить статус типа нагрузки membership
- `PUT /api/v1/mentoring/skill-load-types/{skillLoadTypeId}` — Изменить связь типа нагрузки
- `PUT /api/v1/mentoring/assignments/{assignmentId}/status` — Изменить статус назначения
- `POST /api/v1/mentoring/assignments/{assignmentId}/enrollments` — Добавить enrollment
- `PUT /api/v1/mentoring/enrollments/{enrollmentId}/status` — Изменить статус enrollment
- `PUT /api/v1/mentoring/article-assignments/{articleAssignmentId}` — Изменить назначение статьи
- `GET /api/v1/mentoring/article-progress` — Получить прогресс статей
- `POST /api/v1/mentoring/article-assignments/{articleAssignmentId}/progress` — Обновить прогресс статьи
- `GET /api/v1/assessments/{id}` — Получить ресурс по идентификатору
- `PUT /api/v1/assessments/{id}` — Изменить ресурс
- `GET /api/v1/assessments/{assessmentId}/selection-rules` — Получить правила отбора вопросов
- `PUT /api/v1/assessments/{assessmentId}/selection-rules` — Заменить правила отбора вопросов
- `GET /api/v1/assessments/assignments` — Получить учебные/тестовые назначения
- `GET /api/v1/assessments/assignments/{assignmentId}` — Получить назначение
- `PUT /api/v1/assessments/assignments/{assignmentId}` — Изменить назначение
- `PUT /api/v1/assessments/assignments/{assignmentId}/status` — Изменить статус назначения
- `GET /api/v1/assessments/attempts` — Получить попытки ассессментов
- `GET /api/v1/assessments/attempts/{attemptId}` — Получить попытку
- `POST /api/v1/assessments/assignments/{assignmentId}/attempts` — Начать или продолжить попытку ассессмента
- `GET /api/v1/assessments/attempts/{attemptId}/responses` — Получить ответы попытки
- `POST /api/v1/assessments/attempts/{attemptId}/responses` — Сохранить ответ попытки
- `GET /api/v1/assessments/responses/{responseId}/selected-options` — Получить выбранные варианты ответа
- `POST /api/v1/assessments/attempts/{attemptId}/complete` — Завершить попытку
- `GET /api/v1/users/{id}` — Получить пользователя
- `PUT /api/v1/users/{id}/permissions` — Заменить прямые permissions пользователя

Эти endpoints не следует автоматически удалять. Среди них есть служебные health routes, расширенные read operations и low-level administrative test-attempt API.

## Принцип изменения контракта

При изменении backend route нужно одновременно проверять:

1. соответствующий `frontend/src/api/*.js`;
2. composables/views, использующие API-модуль;
3. security matcher и object-level checks;
4. frontend API contract tests;
5. OpenAPI description;
6. этот раздел документации.
