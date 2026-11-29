# Regression checklist

Checklist предназначен для ручной/полуавтоматической финальной проверки версии после прохождения unit/integration quality gates.

## Базовые автоматические проверки

- [ ] Frontend dependencies установлены через `npm ci`.
- [ ] `npm run quality` завершился успешно.
- [ ] Backend `mvn test` / `mvnw.cmd test` завершился успешно.
- [ ] Docker production/local images собираются.
- [ ] Backend readiness возвращает `200` при доступной БД.

## ИИ

- [ ] Пройдены [ассессмент-кейсы ИИ](./ai-test-cases.md) (при включённом ИИ) или проверено, что при `APP_AI_PROVIDER=none` ИИ-кнопки скрыты, а ассессменты сдаются как раньше.

## Authentication

- [ ] Вход корректными credentials работает.
- [ ] Неверный пароль отклоняется.
- [ ] Refresh восстанавливает истёкший access token.
- [ ] Logout/revoke завершает сессию.
- [ ] Смена пароля требует повторной авторизации согласно contract.
- [ ] Смена аккаунта не показывает данные предыдущего пользователя.

## EMPLOYEE

- [ ] Видны только назначенные навыки.
- [ ] Открывается статья и материалы.
- [ ] Metadata ассессмента не расходует попытку.
- [ ] Новая попытка стартует через assignment.
- [ ] Незавершённая попытка продолжается, а не дублируется.
- [ ] Черновик ответов восстанавливается после возврата.
- [ ] Все четыре типа вопросов можно заполнить.
- [ ] Submit с пропусками требует подтверждения.
- [ ] После submit появляется результат.
- [ ] В Employee UI/API не раскрываются правильные ответы сверх разрешённого контракта.
- [ ] Employee видит только собственные результаты.

## MENTOR

- [ ] Видны только доступные наставнику навыки.
- [ ] CRUD тем работает в доступном skill context.
- [ ] Создание/редактирование всех типов вопросов работает.
- [ ] DOCX import обрабатывает валидный template.
- [ ] Создание ассессмента проходит все шаги wizard.
- [ ] Недостаточный банк вопросов блокирует некорректную конфигурацию.
- [ ] Назначения ассессмента создаются для выбранных команд.
- [ ] Статья создаётся/изменяется и связывается с ассессментами.
- [ ] Материалы загружаются и скачиваются.
- [ ] Course template/version workflow работает.
- [ ] Mentor results cascade возвращает только допустимые данные.

## ADMIN

- [ ] Пользователи фильтруются и открываются.
- [ ] User ↔ Person binding работает.
- [ ] Несколько ролей назначаются корректно.
- [ ] Departments/teams/skills CRUD работает.
- [ ] Team membership add/suspend/restore работает.
- [ ] Department ↔ Skill link/unlink работает.
- [ ] Mentor ↔ Skill assignment работает.
- [ ] Mentoring assignment создаётся и редактируется.
- [ ] Load types управляются корректно.
- [ ] Database backup скачивается.
- [ ] Restore проверяется только на disposable/assessment environment.

## Security

- [ ] EMPLOYEE получает `403` на management/raw attempt/admin operations.
- [ ] MENTOR не получает доступ к объекту другого наставника без соответствующих прав.
- [ ] ADMIN-only backup/restore закрыт для остальных ролей.
- [ ] Object-level ownership проверяется backend, а не только frontend.

## UI / accessibility

- [ ] Light theme читаема.
- [ ] Dark theme читаема.
- [ ] Sidebar mobile drawer открывается/закрывается и восстанавливает focus.
- [ ] Основные controls доступны с клавиатуры.
- [ ] На мобильной ширине нет критического horizontal overflow.
- [ ] Touch targets основных controls остаются удобными.

## Deployment/runtime

- [ ] `docker compose up -d --build` стартует чистое local environment.
- [ ] Persistent volumes не теряются после обычного restart/down.
- [ ] `down -v` используется только при намеренном reset.
- [ ] Nginx `/health` доступен.
- [ ] Backend `/api/v1/status/readiness` доступен.
- [ ] Article files сохраняются после restart container.
