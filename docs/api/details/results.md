# API результатов

Results API имеет отдельную read-модель для mentor/admin и для employee.

## Endpoint'ы

| Метод | Маршрут | Назначение | Доступ | HTTP | Frontend |
|---|---|---|---|---:|---|
| `GET` | `/api/v1/results/mentor/skills` | Получить навыки для просмотра результатов наставником | MENTOR / ADMIN + tests.manage/object access | `200` | `results.api.js` |
| `GET` | `/api/v1/results/employee/skills` | Получить навыки с результатами сотрудника | Authenticated + own data | `200` | `results.api.js` |
| `GET` | `/api/v1/results/mentor/articles` | Получить статьи для фильтра результатов | MENTOR / ADMIN + tests.manage/object access | `200` | `results.api.js` |
| `GET` | `/api/v1/results/mentor/assessments` | Получить тесты для фильтра результатов | MENTOR / ADMIN + tests.manage/object access | `200` | `results.api.js` |
| `GET` | `/api/v1/results/mentor/teams` | Получить команды для фильтра результатов | MENTOR / ADMIN + tests.manage/object access | `200` | `results.api.js` |
| `GET` | `/api/v1/results/mentor/employees` | Получить сотрудников для фильтра результатов | MENTOR / ADMIN + tests.manage/object access | `200` | `results.api.js` |
| `GET` | `/api/v1/results/mentor/data` | Получить результаты наставника/администратора | MENTOR / ADMIN + tests.manage/object access | `200` | `results.api.js` |
| `GET` | `/api/v1/results/employee/data` | Получить собственные результаты сотрудника | Authenticated + own data | `200` | `results.api.js` |

## Mentor/Admin flow

Frontend строит каскад фильтров:

```text
skills → articles → tests → teams → employees → data
```

Соответствующие GET endpoints принимают context query parameters и object-level access checks.

## Employee flow

Employee получает список доступных ему навыков и `employee/data`. Backend сам связывает запрос с текущим Person; произвольный просмотр результатов другого сотрудника через employee namespace не предусмотрен.

## ResultDataResponse

```text
stats
selectedAssessmentName
selectedTeamName
selectedEmployeeName
attemptCount
attempts[]
```

Attempt содержит stats и `results[]` по вопросам.

## Correct answer

`ResultItemResponse.correctAnswer` условно сериализуется и для employee-mode удаляется/не раскрывается. Это принципиальное отличие employee result contract от mentor/admin read model.
