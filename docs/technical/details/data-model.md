# Модель данных

## Общий принцип

Модель данных Skill Check PRO разделяет четыре крупных области:

1. учётные записи и безопасность;
2. корпоративную структуру;
3. учебный контент и нагрузку;
4. тестирование и результаты.

В backend модели представлены JPA-сущностями в `org.santayn.skillcheck.models`.

## Учётная запись и человек

Ключевое разделение:

```mermaid
flowchart LR
    U[User] -->|optional PersonId| P[Person]
    U --> UR[UserRole]
    UR --> R[Role]
    R --> RP[RolePermission]
    RP --> PERM[Permission]
    U --> UP[UserPermission]
    UP --> PERM
    U --> RT[RefreshToken]
```

`User` отвечает за authentication/security:

- login;
- password hash;
- active state;
- roles;
- direct permissions;
- optional `PersonId`.

`Person` отвечает за сведения о человеке в корпоративной модели:

- имя и фамилия;
- дата рождения;
- email;
- телефон.

Это позволяет существовать учётной записи, которая ещё не привязана к корпоративному профилю.

## Корпоративная структура

```mermaid
flowchart TD
    F[Department] --> FS[DepartmentSkill]
    FS --> S[Skill]
    F --> G[Team]
    G --> GM[TeamMembership]
    GM --> P[Person]
    S --> SM[SkillMembership]
    SM --> P
```

`TeamMembership` и `SkillMembership` являются самостоятельными сущностями, а не только join-таблицами. Они содержат статус, время назначения/удаления и примечания.

## Нагрузка наставников

```mermaid
flowchart TD
    SM[SkillMembership] --> TA[MentoringAssignment]
    G[Team] --> TA
    LT[MentoringLoadType] --> TA
    CV[CourseVersion] --> TA
    TA --> TAE[MentoringAssignmentEnrollment]
    GM[TeamMembership] --> TAE
```

`MentoringAssignment` описывает назначение наставника/навыка на команду в конкретном учебном периоде с типом нагрузки и часами.

`MentoringAssignmentEnrollment` связывает конкретный membership сотрудника с учебным назначением.

## Курсы и статьи

```mermaid
flowchart TD
    S[Skill] --> CT[CourseTemplate]
    CT --> CV[CourseVersion]
    CV --> L[Article]
    S --> L
    SM[SkillMembership] --> L
    L --> LM[ArticleMaterial]
    L --> LTL[ArticleAssessmentLink]
    LTL --> T[Test]
    S --> TP[Topic]
```

`CourseTemplate` задаёт логический шаблон курса. `CourseVersion` хранит версию с номером, описанием изменений и состоянием публикации. Статьи могут относиться к конкретной версии.

## Вопросы, ассессменты и результаты

```mermaid
flowchart TD
    TP[Topic] --> Q[Question]
    L[Article] --> Q
    T[Test] --> QR[AssessmentQuestionSelectionRule]
    TP --> QR
    L --> QR
    T --> A[AssessmentAssignment]
    A --> AT[AssessmentAttempt]
    AT --> RESP[QuestionResponse]
    Q --> RESP
    RESP --> SO[SelectedOption]
    Q --> OPT[QuestionOption]
    OPT --> SO
```

### `Test`

Хранит описание ассессмента, количество вопросов, число разрешённых попыток, продолжительность и автора.

### `AssessmentQuestionSelectionRule`

Определяет, из какого контекста и в каком количестве выбирать вопросы, включая количество вопросов каждого типа.

### `AssessmentAssignment`

Связывает ассессмент с учебным контекстом и временным окном доступности. Может быть связан с версией курса, статьёй и/или `MentoringAssignment`.

### `AssessmentAttempt`

Конкретная попытка Person по AssessmentAssignment. Содержит ordinal, статус, время начала/завершения и итоговый score.

### `QuestionResponse`

Ответ на конкретный вопрос внутри попытки. В нём сохраняются текст ответа, корректность и начисленные баллы.

### `SelectedOption`

Фиксирует выбранные варианты ответа для option-based вопросов.

## Важная семантика модели

- `Test` не равен `AssessmentAssignment`: ассессмент описывает содержание и правила, assignment — кому и когда он доступен.
- `AssessmentAttempt` не равен результату как отдельной сущности: итоговый результат собирается из попытки и `QuestionResponse`.
- `User` не равен `Person`.
- Membership-сущности сохраняют контекст назначения и позволяют моделировать жизненный цикл связи.
- Бинарное содержимое материалов статей не хранится в БД; в БД находятся метаданные и путь.
