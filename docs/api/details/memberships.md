# Membership API

Membership — отдельная сущность связи Person с департаментом, командой или навыком. В отличие от простой many-to-many связи она содержит роль, статус, timestamps и notes.

## Endpoint'ы

| Метод | Маршрут | Назначение | Доступ | HTTP | Frontend |
|---|---|---|---|---:|---|
| `GET` | `/api/v1/memberships/departments` | Получить membership департаментов | Authenticated read / ADMIN-authority write | `200` | — |
| `GET` | `/api/v1/memberships/departments/{departmentId}` | Получить участников департамента | Authenticated read / ADMIN-authority write | `200` | — |
| `GET` | `/api/v1/memberships/departments/memberships/{membershipId}` | Получить membership департамента | Authenticated read / ADMIN-authority write | `200` | — |
| `POST` | `/api/v1/memberships/departments/{departmentId}` | Добавить человека на департамент | Authenticated read / ADMIN-authority write | `200` | — |
| `PUT` | `/api/v1/memberships/departments/memberships/{membershipId}/status` | Изменить статус membership департамента | Authenticated read / ADMIN-authority write | `200` | — |
| `PUT` | `/api/v1/memberships/departments/memberships/{membershipId}` | Изменить membership департамента | Authenticated read / ADMIN-authority write | `200` | — |
| `GET` | `/api/v1/memberships/teams` | Получить membership учебных команд | Authenticated read / ADMIN-authority write | `200` | `memberships.api.js` |
| `POST` | `/api/v1/memberships/teams/{teamId}` | Добавить человека в команду | Authenticated read / ADMIN-authority write | `200` | `memberships.api.js` |
| `GET` | `/api/v1/memberships/teams/{teamId}` | Получить membership учебных команд | Authenticated read / ADMIN-authority write | `200` | — |
| `GET` | `/api/v1/memberships/teams/memberships/{membershipId}` | Получить membership команды | Authenticated read / ADMIN-authority write | `200` | — |
| `PUT` | `/api/v1/memberships/teams/memberships/{membershipId}/status` | Изменить статус membership команды | Authenticated read / ADMIN-authority write | `200` | `memberships.api.js` |
| `PUT` | `/api/v1/memberships/teams/memberships/{membershipId}` | Изменить membership команды | Authenticated read / ADMIN-authority write | `200` | — |
| `GET` | `/api/v1/memberships/skills` | Получить membership навыков | Authenticated read / ADMIN-authority write | `200` | `memberships.api.js` |
| `GET` | `/api/v1/memberships/skills/{skillId}` | Получить участников навыка | Authenticated read / ADMIN-authority write | `200` | — |
| `GET` | `/api/v1/memberships/skills/memberships/{membershipId}` | Получить membership навыка | Authenticated read / ADMIN-authority write | `200` | `memberships.api.js` |
| `POST` | `/api/v1/memberships/skills/{skillId}` | Добавить человека к навыку | Authenticated read / ADMIN-authority write | `200` | `memberships.api.js` |
| `PUT` | `/api/v1/memberships/skills/memberships/{membershipId}/status` | Изменить статус membership навыка | Authenticated read / ADMIN-authority write | `200` | `memberships.api.js` |
| `PUT` | `/api/v1/memberships/skills/memberships/{membershipId}` | Изменить membership навыка | Authenticated read / ADMIN-authority write | `200` | `memberships.api.js` |

## Request

```json
{
  "personId": 10,
  "role": 1,
  "notes": "..."
}
```

Status update:

```json
{ "status": 2 }
```

Full update:

```json
{ "status": 1, "notes": "..." }
```

## Фильтрация

Списковые endpoints принимают query parameters вроде `departmentId`, `teamId`, `skillId`, `personId`, `status`, `activeOnly`.

## Контроль доступа

GET-маршруты проходят request-level `authenticated()`, но controller дополнительно ограничивает часть списков текущим Person либо административным контекстом. Изменение membership относится к административным операциям.

## Lifecycle

`status = 3` трактуется как снятие/удаление membership и приводит к заполнению `removedAtUtc`. Возврат к активному статусу очищает `removedAtUtc`.
