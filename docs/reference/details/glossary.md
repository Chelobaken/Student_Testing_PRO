# Термины и сокращения

| Термин | Значение |
|---|---|
| `User` | Учётная запись: login, password hash, роли, permissions, active state и ссылка на `Person`. |
| `Person` | Человек в корпоративной модели: имя, фамилия, дата рождения, email, телефон. |
| `Role` | Системная роль пользователя (`USER`, `EMPLOYEE`, `MENTOR`, `ADMIN`). Не путать с числовым `role` внутри membership. |
| Permission | Машинно-читаемое право вида `tests.manage` или `articles.read`. |
| Membership | Связь `Person` с департаментом, командой или навыком и её жизненный цикл. |
| `DepartmentSkill` | Связь департамента и навыка. |
| `SkillMembership` | Связь человека с навыком; в текущих mentor-flow используется для наставника. |
| `MentoringAssignment` | Нагрузка наставников: наставник/навык/команда/период/тип нагрузки/часы. |
| `MentoringAssignmentEnrollment` | Включение конкретного сотрудника в учебное назначение. |
| `ArticleAssignment` | Назначение статьи внутри `MentoringAssignment`. |
| `EmployeeArticleProgress` | Прогресс сотрудника по назначенной статье. |
| `CourseTemplate` | Логический шаблон курса для навыка. |
| `CourseVersion` | Версия шаблона курса с собственным номером и состоянием публикации. |
| `Article` | Статья курса. Физическая таблица называется `CourseArticles`. |
| `CourseArticleId` | Историческое/контрактное имя ID сущности `Article`; отдельной Entity `CourseArticle` нет. |
| `Topic` | Тематика/тема для учебного контента и банка вопросов. Физическая таблица — `ArticleTopics`. |
| `Question` | Вопрос ассессмента или банка вопросов. Физическая таблица — `AssessmentQuestions`. |
| `Test` | Определение ассессмента: название, правила отбора, лимит попыток и др. |
| `AssessmentAssignment` | Контекст назначения ассессмента: global/course version/article/mentoring assignment, период и статус. |
| `AssessmentAttempt` | Конкретное прохождение назначенного ассессмента человеком. |
| `QuestionResponse` | Ответ конкретной попытки на конкретный вопрос. |
| `SelectedOption` | Выбранный вариант ответа в `QuestionResponse`. |
| Result / Результат | Не отдельная JPA Entity. API результатов строится из `AssessmentAttempt`, `QuestionResponse` и связанного учебного контекста. |
| `public/learning` | Employee-facing API. Несмотря на слово `public`, эти маршруты требуют authentication. |
| Workspace | Рабочее пространство frontend для `EMPLOYEE`, `MENTOR` или `ADMIN`. |
| Assignment | Перегруженный термин: может означать `MentoringAssignment`, `ArticleAssignment` или `AssessmentAssignment`; всегда уточняйте тип. |
| DTO | Data Transfer Object — внешний request/response-контракт API. |
| SPA | Single Page Application — frontend Vue. |
| API | REST API под `/api/v1`. |
| LLM | Локальная языковая модель, опционально используемая для проверки текстовых ответов. |

Подробнее о предметной модели: [Technical: модель данных](../../technical/details/data-model.md).
