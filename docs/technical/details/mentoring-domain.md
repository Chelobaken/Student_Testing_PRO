# Нагрузка наставников

## Назначение

Mentoring domain связывает наставника, навык и команду в конкретном учебном периоде. Именно эта модель определяет, в каком контексте наставник ведёт навык и каким сотрудникам затем могут назначаться учебные активности.

## `MentoringAssignment`

Основные поля:

- `SkillMembershipId`;
- `TeamId`;
- `LoadTypeId`;
- optional `CourseVersionId`;
- period;
- study course;
- org year;
- hours per week;
- status;
- notes.

```mermaid
flowchart LR
    SM[SkillMembership] --> TA[MentoringAssignment]
    G[Team] --> TA
    LT[MentoringLoadType] --> TA
    CV[CourseVersion] --> TA
```

## `MentoringLoadType`

Отдельный справочник типов нагрузки. Он позволяет не жёстко зашивать в код названия вроде «статья», «практика», «лабораторная».

## `SkillMembershipLoadType`

Позволяет связать membership наставника по навыку с допустимыми/назначенными типами нагрузки.

## Enrollment сотрудников

`MentoringAssignmentEnrollment` связывает:

- `MentoringAssignment`;
- `TeamMembership`;
- `Team`.

Тем самым система может зафиксировать состав сотрудников внутри конкретного наставнического назначения, а не только динамически смотреть текущий состав команды.

```mermaid
flowchart TD
    TA[MentoringAssignment] --> E[MentoringAssignmentEnrollment]
    GM[TeamMembership] --> E
    G[Team] --> GM
```

## Связь с ассессментами

`AssessmentAssignment` может ссылаться на `MentoringAssignment`. Это даёт ассессменту конкретный учебный контекст и позволяет определить, кому доступно прохождение.

## Связь с курсом

`MentoringAssignment` может ссылаться на `CourseVersion`, фиксируя версию учебного курса, используемую в конкретном назначении.

## Доступ наставника

Наставник работает не со всеми навыками системы, а с навыками/контекстами, которые ему назначены. Object-level authorization использует эти связи для ограничения CRUD учебного контента и просмотра результатов.

## Состояния и история

Mentoring assignment содержит статус вместо модели, предполагающей обязательное физическое удаление записи. Конкретные отображаемые названия статусов определяются прикладным слоем/UI и будут перечислены в справочной документации.
