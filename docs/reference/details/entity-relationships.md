# Ключевые связи сущностей

Ниже приведена справочная, а не исчерпывающая ER-модель.

## Учётная запись

```text
User
├── Person
├── UserRole → Role → RolePermission → Permission
├── UserPermission → Permission
└── RefreshToken
```

## Корпоративная структура

```text
Department
├── Team
└── DepartmentSkill → Skill

Person
├── DepartmentMembership → Department
├── TeamMembership → Team
└── SkillMembership → Skill
```

## Нагрузка

```text
SkillMembership (mentor)
        ↓
MentoringAssignment
├── Skill
├── Team
├── MentoringLoadType
├── CourseVersion
├── MentoringAssignmentEnrollment → employee membership
└── ArticleAssignment → Article
                     └── EmployeeArticleProgress
```

## Курсы и контент

```text
Skill
  ↓
CourseTemplate
  ↓
CourseVersion
  ↓
Article
├── ArticleMaterial
├── Topic
└── ArticleAssessmentLink → Test
```

В `Article` также остаётся legacy-compatible `linkedAssessmentId` наряду с `ArticleAssessmentLink`.

## Тестирование

```text
Test
├── AssessmentQuestionSelectionRule
├── AssessmentAssignment
│     └── AssessmentAttempt
│           └── QuestionResponse
│                 └── SelectedOption
└── Question / Topic question bank
      └── QuestionOption
```

Подробная модель: [Technical: testing domain](../../technical/details/testing-domain.md).
