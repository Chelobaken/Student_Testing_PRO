# Тестирование

## Центральная модель

Тестовый домен разделяет четыре понятия:

```text
Question bank  -> из чего можно выбрать
Test           -> правила и параметры ассессмента
AssessmentAssignment -> кому/где/когда ассессмент доступен
AssessmentAttempt    -> конкретное прохождение сотрудником
```

Смешивать эти сущности нельзя: каждая отвечает за отдельный этап жизненного цикла.

## Вопросы

`Question` (`AssessmentQuestions`) поддерживает четыре типа:

| Код | Тип |
|---:|---|
| 1 | single choice |
| 2 | multiple choice |
| 3 | matching |
| 4 | text |

Общие поля:

- context (`AssessmentId`, `CourseArticleId`, `TopicId`);
- `Type`;
- текст вопроса;
- points;
- ordinal;
- correct answer для соответствующих типов;
- active flag.

`QuestionOption` содержит варианты для option-based вопросов. Matching использует согласованный формат пар, а текстовый тип — `CorrectAnswer`.

## `Test`

Содержит:

- title;
- description;
- duration;
- attempts allowed;
- question count;
- author Person.

Поле `Duration` существует в модели, однако server-authoritative deadline попытки сейчас не реализован полностью — см. ограничения.

## Правила выбора вопросов

`AssessmentQuestionSelectionRule` задаёт:

- контекст Topic или Article;
- общее `QuestionCount`;
- количество single/multiple/matching/text;
- ordinal.

При создании попытки `AssessmentService` выбирает требуемые активные вопросы и дополняет оставшуюся квоту из разрешённого пула.

```mermaid
flowchart TD
    R[AssessmentQuestionSelectionRule] --> P[Candidate question pool]
    P --> S[Required counts by type]
    S --> F[Fill remaining quota]
    F --> A[Attempt question set]
```

## Назначение ассессмента

`AssessmentAssignment` содержит:

- `AssessmentId`;
- scope;
- optional CourseVersion;
- optional Article;
- optional MentoringAssignment;
- `AvailableFromUtc`;
- `AvailableUntilUtc`;
- status.

Это объект доступности, а не сам ассессмент.

## Начало попытки

Для сотрудника корректный поток идёт через public learning API и assignment.

При начале backend должен проверить:

1. аутентификацию;
2. наличие Person;
3. принадлежность к учебному назначению;
4. статус и временное окно AssessmentAssignment;
5. лимит попыток;
6. наличие/валидность вопросов;
7. отсутствие другой активной попытки.

## Конкурентный старт

Критичные записи блокируются pessimistic lock. Дополнительно в PostgreSQL есть уникальное ограничение на одну активную попытку для пары assignment/person.

Таким образом race condition защищён двумя слоями:

```text
transaction lock
+
database uniqueness
```

## Лимит попыток

Фактическая серверная логика считает использованные попытки по Employee/Person и Test. Поэтому лимит относится к ассессменту для пользователя и может охватывать несколько assignment одного Test.

Это важная бизнес-семантика и должна учитываться при дальнейшем изменении модели назначений.

## Фиксация набора вопросов

После выбора вопросов для попытки создаются `QuestionResponse`. Благодаря этому конкретная попытка имеет зафиксированный набор, даже если банк вопросов позднее изменится.

## Отправка ответов

Ответы записываются в `QuestionResponse` и `SelectedOption`. Итоговая проверка выполняется backend.

Frontend не должен самостоятельно начислять итоговый score.

## Оценивание

Для option/matching/text типов `AssessmentService` определяет correctness и awarded points. Текстовые ответы делегируются `TextAnswerEvaluationService`.

## Завершение

После оценки попытка получает completed state, `CompletedAt` и итоговый `Score`. Результаты затем строятся из попытки и responses.

## Клиентский черновик

`sessionStorage` на frontend сохраняет ответы для UX-восстановления, но не является серверной фиксацией попытки. Детали — в [frontend-state-and-lifecycle.md](./frontend-state-and-lifecycle.md).
