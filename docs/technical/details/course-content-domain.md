# Курсы, статьи и учебный контент

## Шаблон и версия курса

Проект разделяет постоянную идентичность курса и его версии.

```mermaid
flowchart TD
    S[Skill] --> CT[CourseTemplate]
    CT --> CV1[CourseVersion 1]
    CT --> CV2[CourseVersion 2]
    CV1 --> L1[Articles]
    CV2 --> L2[Articles]
```

### `CourseTemplate`

Хранит:

- `SkillId`;
- `AuthorPersonId`;
- name;
- public visibility;
- created timestamp.

### `CourseVersion`

Хранит:

- номер версии;
- title/description;
- publication flag;
- creator;
- publisher и время публикации;
- change notes.

Версионирование позволяет создавать новую редакцию курса без перезаписи смысловой истории предыдущей версии.

## Статьи

`Article` (`CourseArticles`) может быть связана с:

- Skill;
- SkillMembership наставника;
- CourseVersion;
- ordinal;
- title и description;
- content folder key;
- linked test;
- publication flag.

Порядок статей хранится явно через `Ordinal` и поддерживается индексами уникальности в relevant context.

## Темы

`Topic` служит контекстом банка вопросов и может использоваться правилами выбора вопросов ассессмента. Темы упорядочиваются и принадлежат предметному/наставническому контексту.

## Связь статьи и ассессмента

В текущей модели одновременно присутствуют два механизма:

1. legacy/compatibility поле `Article.LinkedAssessmentId`;
2. таблица `ArticleAssessmentLinks`, позволяющая связывать одну статью с несколькими ассессментами.

`schema.sql` содержит перенос/синхронизацию существующих связей в link-таблицу. Это переходная модель и она отдельно отмечена в [technical-limitations.md](./technical-limitations.md).

## Материалы статьи

`ArticleMaterial` хранит метаданные материала, а файл лежит во внешнем файловом хранилище. Детали — в [file-storage-and-import.md](./file-storage-and-import.md).

## Публикация

Статья имеет `IsPublic`; версия курса — `IsPublished`; шаблон — `IsPublic`. Эти признаки отвечают за разные уровни видимости и не являются взаимозаменяемыми.

## Авторство и domain ownership

Контент связан с Person/SkillMembership. Это используется не только для отображения автора, но и для object-level authorization наставника.
