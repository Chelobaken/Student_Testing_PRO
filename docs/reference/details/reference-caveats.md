# Неоднозначности и оговорки справочника

Этот файл перечисляет значения, которые нельзя безопасно воспринимать как единый глобальный enum.

## Membership `role`

Backend использует числовое поле `role` в разных membership-контекстах, однако его значение не совпадает с системными `EMPLOYEE/MENTOR/ADMIN`.

В seed-коде одновременно существуют:

```text
MEMBERSHIP_ROLE_MENTOR = 1
MEMBERSHIP_ROLE_EMPLOYEE = 1
```

То есть `role=1` в `SkillMembership` и `TeamMembership` имеет контекстно разный смысл. Не создавайте глобальный справочник `1 = mentor` или `1 = employee`.

## Статусы разных сущностей

`status=1` также не глобален:

```text
AssessmentAssignment     1 = Черновик
MentoringAssignment 1 = Активно
```

Всегда используйте таблицу статусов конкретной сущности.

## Неполностью формализованные статусы

Для следующих полей код задаёт диапазон, но не хранит единый канонический набор подписей:

- `MentoringAssignmentEnrollment.status` (`1..4`);
- `ArticleAssignment.status` (`1..4`);
- `EmployeeArticleProgress.status=3`;
- `EmployeeArticleProgress.completionSource` (`1..3`).

Документация намеренно не придумывает значения, которых нет в текущем контракте.

## Frontend error codes

Frontend знает несколько более предметных error codes, которых backend сейчас не гарантирует. Используйте [api-error-codes.md](./api-error-codes.md) и различайте реальные backend codes и frontend-reserved values.

## `public/learning`

Путь содержит `public`, но требует authentication. Это employee-facing API, а не anonymous API.

## `Result`

В интерфейсе и API есть результаты, однако отдельной JPA Entity `Result` нет.

## `CourseArticleId`

Это ID сущности `Article`, физически хранящейся в `CourseArticles`; отдельного класса `CourseArticle` нет.

## `Article.linkedAssessmentId`

Это legacy/single-test compatibility field. Актуальная множественная связь статьи с ассессментами представлена `ArticleAssessmentLink`.

## Схема БД

Текущая схема развивается через сочетание JPA/Hibernate и `schema.sql`, а не через версионированные migrations. Поэтому справочник таблиц описывает текущий snapshot, а не стабильную migration contract history.
