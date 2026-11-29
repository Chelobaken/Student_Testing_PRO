# Scope назначения ассессмента

`AssessmentAssignment.scope` определяет контекст назначения ассессмента.

| Scope | Значение | Допустимый target |
|---:|---|---|
| `1` | Global | Все target ID должны быть `null`. |
| `2` | CourseVersion | Только `courseVersionId`. |
| `3` | Article | Только `courseArticleId` (`Article.id`). |
| `4` | MentoringAssignment / team context | Только `mentoringAssignmentId`. |

Backend проверяет, что для scope задан ровно подходящий target и что соответствующая сущность существует.

Также для одного ассессмента запрещено создавать дублирующее назначение с тем же scope и target.
