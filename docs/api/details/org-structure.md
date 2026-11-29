# Корпоративная структура

CRUD API для департаментов, команд и навыков. Эти справочники образуют основу административной настройки процесса обучения.

## Endpoint'ы

| Метод | Маршрут | Назначение | Доступ | HTTP | Frontend |
|---|---|---|---|---:|---|
| `GET` | `/api/v1/departments` | Получить список ресурсов | Authenticated read / ADMIN or org.manage write | `200` | `departments.api.js` |
| `GET` | `/api/v1/departments/{id}` | Получить ресурс по идентификатору | Authenticated read / ADMIN or org.manage write | `200` | `departments.api.js` |
| `GET` | `/api/v1/departments/{id}/skills` | Получить связанные навыки | Authenticated read / ADMIN or org.manage write | `200` | `departments.api.js` |
| `POST` | `/api/v1/departments` | Создать ресурс | Authenticated read / ADMIN or org.manage write | `200` | `departments.api.js` |
| `PUT` | `/api/v1/departments/{id}` | Изменить ресурс | Authenticated read / ADMIN or org.manage write | `200` | `departments.api.js` |
| `DELETE` | `/api/v1/departments/{id}` | Удалить ресурс | Authenticated read / ADMIN or org.manage write | `204` | `departments.api.js` |
| `POST` | `/api/v1/departments/{departmentId}/skills/{skillId}` | Связать департамент и навык | Authenticated read / ADMIN or org.manage write | `204` | `departments.api.js` |
| `DELETE` | `/api/v1/departments/{departmentId}/skills/{skillId}` | Удалить связь департамента и навыка | Authenticated read / ADMIN or org.manage write | `204` | `departments.api.js` |
| `GET` | `/api/v1/teams` | Получить список ресурсов | Authenticated read / ADMIN or org.manage write | `200` | `teams.api.js` |
| `GET` | `/api/v1/teams/{id}` | Получить ресурс по идентификатору | Authenticated read / ADMIN or org.manage write | `200` | `teams.api.js` |
| `POST` | `/api/v1/teams` | Создать ресурс | Authenticated read / ADMIN or org.manage write | `200` | `teams.api.js` |
| `PUT` | `/api/v1/teams/{id}` | Изменить ресурс | Authenticated read / ADMIN or org.manage write | `200` | `teams.api.js` |
| `DELETE` | `/api/v1/teams/{id}` | Удалить ресурс | Authenticated read / ADMIN or org.manage write | `204` | `teams.api.js` |
| `GET` | `/api/v1/skills` | Получить список ресурсов | Authenticated read / ADMIN or org.manage write | `200` | `skills.api.js` |
| `GET` | `/api/v1/skills/{id}` | Получить ресурс по идентификатору | Authenticated read / ADMIN or org.manage write | `200` | `skills.api.js` |
| `GET` | `/api/v1/skills/{id}/departments` | Получить связанные департаменты | Authenticated read / ADMIN or org.manage write | `200` | — |
| `POST` | `/api/v1/skills` | Создать ресурс | Authenticated read / ADMIN or org.manage write | `200` | `skills.api.js` |
| `PUT` | `/api/v1/skills/{id}` | Изменить ресурс | Authenticated read / ADMIN or org.manage write | `200` | `skills.api.js` |
| `DELETE` | `/api/v1/skills/{id}` | Удалить ресурс | Authenticated read / ADMIN or org.manage write | `204` | `skills.api.js` |

## Основные request contracts

**Department**

```json
{ "name": "...", "code": "...", "description": "..." }
```

**Team**

```json
{ "name": "...", "code": "...", "departmentId": 1 }
```

**Skill**

```json
{ "name": "...", "description": "..." }
```

## Department ↔ Skill

Связь управляется command endpoints:

```text
POST   /departments/{departmentId}/skills/{skillId}
DELETE /departments/{departmentId}/skills/{skillId}
```

Для чтения доступны оба направления: `/departments/{id}/skills` и `/skills/{id}/departments`.

## Доступ

Чтение корпоративных справочников доступно аутентифицированным пользователям. Запись требует ADMIN или `org.manage`.
