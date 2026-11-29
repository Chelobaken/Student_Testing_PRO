# Матрица ролей и permissions

Таблица отражает **базовое seed-распределение DataLoader**, а не неизменяемый enum. Администратор может изменить role-permission associations.

| Permission | ADMIN | MENTOR | EMPLOYEE |
|---|:---:|:---:|:---:|
| `users.read` | ✓ |  |  |
| `users.write` | ✓ |  |  |
| `roles.manage` | ✓ |  |  |
| `people.read` | ✓ | ✓ |  |
| `people.write` | ✓ | ✓ |  |
| `org.manage` | ✓ | ✓ |  |
| `courses.manage` | ✓ | ✓ |  |
| `mentoring.manage` | ✓ | ✓ |  |
| `tests.manage` | ✓ | ✓ |  |
| `questions.manage` | ✓ | ✓ |  |
| `tests.take` | ✓ |  | ✓ |
| `articles.read` | ✓ | ✓ | ✓ |

Роль `USER` создаётся DataLoader, но отдельный набор permissions для неё не назначается.

Даже при наличии permission наставнические операции дополнительно ограничиваются проверками владения/контекста через `CurrentUserAccessService`.
