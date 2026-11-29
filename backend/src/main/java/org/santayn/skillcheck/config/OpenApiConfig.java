package org.santayn.skillcheck.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Employee Assessment Platform API",
                version = "1.0",
                description = "REST API для платформы тестирования сотрудников. Документация включает публичные сценарии обучения, административное управление учебной структурой, ассессменты, вопросы, попытки, результаты и JWT-авторизацию через bearerAuth."
        )
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        in = SecuritySchemeIn.HEADER
)
public class OpenApiConfig {

    private static final Map<String, String> TAG_DESCRIPTIONS = tagDescriptions();
    private static final Map<OperationKey, OperationDoc> OPERATION_DOCS = operationDocs();

    @Bean
    public OpenApiCustomizer describeOperations() {
        return openApi -> {
            openApi.setTags(TAG_DESCRIPTIONS.entrySet()
                    .stream()
                    .map(entry -> new Tag().name(entry.getKey()).description(entry.getValue()))
                    .toList());

            if (openApi.getPaths() == null) {
                return;
            }

            openApi.getPaths().forEach((path, pathItem) -> pathItem.readOperationsMap()
                    .forEach((method, operation) -> describeOperation(path, method, operation)));
        };
    }

    private static void describeOperation(String path, PathItem.HttpMethod method, Operation operation) {
        String normalizedPath = normalizePath(path);
        OperationDoc doc = OPERATION_DOCS.get(new OperationKey(method.name(), normalizedPath));
        if (doc == null) {
            String tag = fallbackTag(normalizedPath);
            operation.setSummary(method.name() + " " + normalizedPath);
            operation.setDescription("Операция REST API для пути `" + normalizedPath
                    + "`. Используйте параметры пути, query-параметры и тело запроса согласно схемам Swagger.");
            operation.setTags(List.of(tag));
            describeRequestAndResponses(operation, method.name() + " " + normalizedPath);
            return;
        }

        operation.setSummary(doc.summary());
        operation.setDescription(doc.description());
        operation.setTags(List.of(doc.tag()));
        describeRequestAndResponses(operation, doc.summary());
    }

    private static void describeRequestAndResponses(Operation operation, String operationSummary) {
        if (operation.getRequestBody() != null && isBlank(operation.getRequestBody().getDescription())) {
            operation.getRequestBody().setDescription("Тело запроса для операции: " + operationSummary
                    + ". Заполните поля по схеме ниже; обязательные поля отмечены в Swagger как required.");
        }

        if (operation.getResponses() == null) {
            return;
        }

        operation.getResponses().forEach((status, response) -> {
            String currentDescription = response.getDescription();
            if (!isDefaultResponseDescription(currentDescription)) {
                return;
            }
            if ("204".equals(status)) {
                response.setDescription("Операция выполнена успешно, тело ответа отсутствует.");
                return;
            }
            if (status.startsWith("2")) {
                response.setDescription("Успешный ответ для операции: " + operationSummary
                        + ". Формат данных описан в схеме ответа ниже.");
            }
        });
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static boolean isDefaultResponseDescription(String description) {
        return isBlank(description)
                || "OK".equals(description)
                || "Created".equals(description)
                || "Accepted".equals(description)
                || "No Content".equals(description);
    }

    private static String normalizePath(String path) {
        return path;
    }

    private static String fallbackTag(String path) {
        if (path.startsWith("/api/v1/auth")) {
            return "Аутентификация";
        }
        if (path.startsWith("/api/v1/public/learning")) {
            return "Публичное обучение";
        }
        if (path.startsWith("/api/v1/results")) {
            return "Результаты";
        }
        if (path.startsWith("/api/v1/assessments")) {
            return "Ассессменты";
        }
        if (path.startsWith("/api/v1/questions")) {
            return "Вопросы";
        }
        if (path.startsWith("/api/v1/mentoring")) {
            return "Нагрузка наставников";
        }
        if (path.startsWith("/api/v1/memberships")) {
            return "Участники";
        }
        if (path.startsWith("/api/v1/courses")) {
            return "Курсы";
        }
        if (path.startsWith("/api/v1/articles")) {
            return "Статьи";
        }
        if (path.startsWith("/api/v1/users")) {
            return "Пользователи";
        }
        if (path.startsWith("/api/v1/roles")) {
            return "Роли и права";
        }
        if (path.startsWith("/api/v1/departments")) {
            return "Департаменты";
        }
        if (path.startsWith("/api/v1/teams")) {
            return "Команды";
        }
        if (path.startsWith("/api/v1/skills")) {
            return "Навыки";
        }
        return "Система";
    }

    private static Map<String, String> tagDescriptions() {
        Map<String, String> tags = new LinkedHashMap<>();
        tags.put("Система", "Служебные проверки работоспособности backend.");
        tags.put("Аутентификация", "Вход, регистрация, обновление и отзыв JWT-токенов, смена пароля и данные текущего пользователя.");
        tags.put("Департаменты", "CRUD-операции для департаментов: создание, просмотр, изменение и удаление справочника департаментов.");
        tags.put("Команды", "CRUD-операции для учебных команд и их привязки к департаментам.");
        tags.put("Навыки", "CRUD-операции для навыков, которые используются в курсах, нагрузке и результатах.");
        tags.put("Пользователи", "Управление учетными записями, профилями людей, активностью пользователей, ролями и индивидуальными правами.");
        tags.put("Роли и права", "Справочники ролей и permissions, а также настройка прав, входящих в роль.");
        tags.put("Курсы", "Шаблоны курсов, версии курсов, публикация и снятие публикации учебного материала.");
        tags.put("Статьи", "Статьи внутри версии курса: порядок, контент, публичность и базовые CRUD-операции.");
        tags.put("Участники", "Membership-записи людей на департаментах, в командах и по навыкам с ролями, статусами и заметками.");
        tags.put("Нагрузка наставников", "Типы нагрузки, наставнические назначения, enrollments, назначение статей и прогресс сотрудников.");
        tags.put("Ассессменты", "Создание ассессментов, правила выбора вопросов, назначения, попытки, ответы и завершение попыток.");
        tags.put("Вопросы", "Вопросы ассессментов, варианты ответов, активность вопросов и импорт вопросов из Word DOCX.");
        tags.put("Публичное обучение", "Публичные учебные сценарии фронтенда: чтение навыков и статей, старт попытки и отправка ответов сотрудником.");
        tags.put("Результаты", "Выборки для наставника: доступные навыки, статьи, ассессменты, команды, сотрудники и статистика ответов.");
        return tags;
    }

    private static Map<OperationKey, OperationDoc> operationDocs() {
        Map<OperationKey, OperationDoc> docs = new LinkedHashMap<>();

        put(docs, "GET", "/api/v1/status", "Система", "Проверить состояние API",
                "Liveness-проверка: подтверждает, что процесс Spring отвечает, но не проверяет PostgreSQL.");
        put(docs, "GET", "/api/v1/status/readiness", "Система", "Проверить готовность API",
                "Readiness-проверка: выполняет SELECT 1 и возвращает 200 только при доступной PostgreSQL.");

        put(docs, "POST", "/api/v1/auth/login", "Аутентификация", "Войти в систему",
                "Проверяет логин и пароль пользователя, создает пару access/refresh токенов и учитывает выбранный тип времени жизни сессии. IP-адрес и User-Agent сохраняются для аудита refresh-токена.");
        put(docs, "POST", "/api/v1/auth/register", "Аутентификация", "Зарегистрировать пользователя",
                "Создает новую учетную запись без привязки к существующей персоне и сразу возвращает JWT-токены. Привязку personId выполняет администратор отдельной защищенной операцией.");
        put(docs, "POST", "/api/v1/auth/refresh", "Аутентификация", "Обновить токены",
                "Принимает refreshToken, проверяет его актуальность и выдает новую пару токенов. Новый refresh-токен привязывается к текущему IP-адресу и User-Agent клиента.");
        put(docs, "POST", "/api/v1/auth/revoke", "Аутентификация", "Отозвать refresh-токен",
                "Деактивирует переданный refreshToken текущего авторизованного пользователя. После отзыва токен нельзя использовать для продления сессии.");
        put(docs, "POST", "/api/v1/auth/change-password", "Аутентификация", "Сменить пароль",
                "Проверяет текущий пароль авторизованного пользователя и сохраняет новый пароль. Операция требует действующий Bearer JWT в заголовке Authorization.");
        put(docs, "GET", "/api/v1/auth/me", "Аутентификация", "Получить текущего пользователя",
                "Возвращает сведения о текущей авторизованной учетной записи: логин, personId, роли, permissions и связанные данные профиля.");

        put(docs, "GET", "/api/v1/departments", "Департаменты", "Получить список департаментов",
                "Возвращает полный список департаментов из справочника. Ответ используется на страницах управления командами, сотрудниками и учебной структурой.");
        put(docs, "GET", "/api/v1/departments/{id}", "Департаменты", "Получить департамент по ID",
                "Возвращает одну запись департамента по идентификатору. Если департамент не найден, API вернет стандартную ошибку обработки запроса.");
        put(docs, "POST", "/api/v1/departments", "Департаменты", "Создать департамент",
                "Создает департамент с названием, коротким кодом и необязательным описанием. Код используется как компактное обозначение департамента в интерфейсе.");
        put(docs, "PUT", "/api/v1/departments/{id}", "Департаменты", "Обновить департамент",
                "Изменяет название, код и описание существующего департамента. Идентификатор берется из пути, а новые значения из тела запроса.");
        put(docs, "DELETE", "/api/v1/departments/{id}", "Департаменты", "Удалить департамент",
                "Удаляет департамент по идентификатору. Перед удалением убедитесь, что на департамент не завязаны активные команды или membership-записи.");

        put(docs, "GET", "/api/v1/teams", "Команды", "Получить список команд",
                "Возвращает учебные команды. Query-параметр departmentId позволяет ограничить список командами конкретного департамента.");
        put(docs, "GET", "/api/v1/teams/{id}", "Команды", "Получить команду по ID",
                "Возвращает карточку учебной команды: идентификатор, название, код и департамент, к которому она относится.");
        put(docs, "POST", "/api/v1/teams", "Команды", "Создать учебную команду",
                "Создает команду с названием, кодом и обязательной привязкой к департаменту. Используется перед добавлением сотрудников в команду.");
        put(docs, "PUT", "/api/v1/teams/{id}", "Команды", "Обновить учебную команду",
                "Обновляет название, код и департамент существующей команды. Идентификатор изменяемой команды передается в пути.");
        put(docs, "DELETE", "/api/v1/teams/{id}", "Команды", "Удалить учебную команду",
                "Удаляет команду по идентификатору. Перед удалением проверьте, что команда не используется в нагрузке наставников или активных memberships.");

        put(docs, "GET", "/api/v1/skills", "Навыки", "Получить список навыков",
                "Возвращает все навыки, доступные в справочнике платформы. Навыки являются базой для курсов, наставнической нагрузки и отчетов.");
        put(docs, "GET", "/api/v1/skills/{id}", "Навыки", "Получить навык по ID",
                "Возвращает название и описание конкретного навыка по его идентификатору.");
        put(docs, "POST", "/api/v1/skills", "Навыки", "Создать навык",
                "Создает новый навык с названием и необязательным описанием. После создания навык можно использовать при создании шаблонов курсов.");
        put(docs, "PUT", "/api/v1/skills/{id}", "Навыки", "Обновить навык",
                "Изменяет название и описание существующего навыка. Идентификатор навыка берется из URL.");
        put(docs, "DELETE", "/api/v1/skills/{id}", "Навыки", "Удалить навык",
                "Удаляет навык по идентификатору. Операция подходит только для записей, которые больше не используются курсами и назначениями.");

        put(docs, "GET", "/api/v1/users", "Пользователи", "Получить список пользователей",
                "Возвращает учетные записи пользователей вместе с ролями, permissions, активностью и связанной персоной, если она назначена.");
        put(docs, "GET", "/api/v1/users/{id}", "Пользователи", "Получить пользователя по ID",
                "Возвращает подробную карточку пользователя по идентификатору учетной записи.");
        put(docs, "GET", "/api/v1/users/me", "Пользователи", "Получить свой профиль",
                "Возвращает данные текущего авторизованного пользователя на основе JWT-токена. Используется фронтендом для отображения меню и прав доступа.");
        put(docs, "GET", "/api/v1/users/people", "Пользователи", "Получить список персон",
                "Возвращает справочник физических лиц: имя, фамилию, дату рождения, email и телефон. Персоны могут быть связаны с пользователями и membership-записями.");
        put(docs, "GET", "/api/v1/users/people/{personId}", "Пользователи", "Получить персону по ID",
                "Возвращает одну запись person по идентификатору. Используется при редактировании профиля человека или привязке к учетной записи.");
        put(docs, "POST", "/api/v1/users/people", "Пользователи", "Создать персону",
                "Создает запись физического лица с именем, фамилией, email, датой рождения и телефоном. После создания администратор может привязать personId к учетной записи и использовать его в memberships.");
        put(docs, "PUT", "/api/v1/users/people/{personId}", "Пользователи", "Обновить персону",
                "Обновляет персональные данные существующей записи person. Идентификатор берется из пути, новые значения передаются в JSON-теле.");
        put(docs, "PUT", "/api/v1/users/{id}/active", "Пользователи", "Изменить активность пользователя",
                "Включает или отключает учетную запись пользователя. Неактивный пользователь не должен проходить обычную авторизацию в системе.");
        put(docs, "PUT", "/api/v1/users/{id}/person", "Пользователи", "Привязать персону к пользователю",
                "Администратор привязывает существующий personId к учетной записи. Значение null снимает текущую привязку; одна персона не может принадлежать двум пользователям.");
        put(docs, "PUT", "/api/v1/users/{id}/roles", "Пользователи", "Назначить роли пользователю",
                "Полностью заменяет набор ролей пользователя на переданный список roleIds. Используйте для выдачи ролей EMPLOYEE, MENTOR, ADMIN и других настроенных ролей.");
        put(docs, "PUT", "/api/v1/users/{id}/permissions", "Пользователи", "Назначить индивидуальные права",
                "Полностью заменяет индивидуальные permissions пользователя. Эти права дополняют или уточняют доступ, который пользователь получает через роли.");

        put(docs, "GET", "/api/v1/roles", "Роли и права", "Получить список ролей",
                "Возвращает все роли платформы вместе с описаниями и связанными permissions. Используется в административном управлении доступом.");
        put(docs, "POST", "/api/v1/roles", "Роли и права", "Создать роль",
                "Создает новую роль с именем и описанием. После создания к роли можно привязать permissions отдельной операцией.");
        put(docs, "GET", "/api/v1/roles/permissions", "Роли и права", "Получить список permissions",
                "Возвращает справочник доступных permissions, которые можно назначать ролям или конкретным пользователям.");
        put(docs, "POST", "/api/v1/roles/permissions", "Роли и права", "Создать permission",
                "Создает новое право доступа с системным именем и описанием. Используйте для расширения модели доступа без изменения существующих ролей.");
        put(docs, "PUT", "/api/v1/roles/{id}/permissions", "Роли и права", "Настроить права роли",
                "Полностью заменяет список permissions, входящих в указанную роль. Все пользователи с этой ролью получат обновленный набор прав.");

        put(docs, "GET", "/api/v1/courses/templates", "Курсы", "Получить шаблоны курсов",
                "Возвращает шаблоны курсов с фильтрами по skillId, authorPersonId и признаку publicOnly. Шаблон объединяет версии курса по одному навыку.");
        put(docs, "GET", "/api/v1/courses/templates/{templateId}", "Курсы", "Получить шаблон курса",
                "Возвращает один шаблон курса по идентификатору: навык, автор, название и признак публичной видимости.");
        put(docs, "POST", "/api/v1/courses/templates", "Курсы", "Создать шаблон курса",
                "Создает шаблон курса для выбранного навыка и автора. Версии курса создаются отдельно внутри этого шаблона.");
        put(docs, "PUT", "/api/v1/courses/templates/{templateId}", "Курсы", "Обновить шаблон курса",
                "Изменяет навык, автора, название и публичность существующего шаблона курса.");
        put(docs, "DELETE", "/api/v1/courses/templates/{templateId}", "Курсы", "Удалить шаблон курса",
                "Удаляет шаблон курса по идентификатору. Операция должна применяться только к шаблонам, которые не используются активными версиями и назначениями.");
        put(docs, "PUT", "/api/v1/courses/versions/{versionId}/publish", "Курсы", "Опубликовать версию курса",
                "Помечает версию курса как опубликованную и сохраняет идентификатор наставника или администратора, выполнившего публикацию.");
        put(docs, "PUT", "/api/v1/courses/versions/{versionId}/unpublish", "Курсы", "Снять публикацию версии курса",
                "Делает версию курса недоступной в публичных учебных сценариях. Сама версия и ее статьи остаются в базе для редактирования.");
        put(docs, "GET", "/api/v1/courses/templates/{templateId}/versions", "Курсы", "Получить версии шаблона",
                "Возвращает все версии курса внутри указанного шаблона. Версии позволяют вести историю изменений и публиковать стабильные материалы.");
        put(docs, "GET", "/api/v1/courses/versions/{versionId}", "Курсы", "Получить версию курса",
                "Возвращает конкретную версию курса: номер версии, заголовок, описание, автора, статус публикации и заметки об изменениях.");
        put(docs, "POST", "/api/v1/courses/templates/{templateId}/versions", "Курсы", "Создать версию курса",
                "Создает новую версию курса внутри шаблона. Можно сразу указать номер версии, заголовок, описание, автора, публикацию и changeNotes.");
        put(docs, "PUT", "/api/v1/courses/versions/{versionId}", "Курсы", "Обновить версию курса",
                "Изменяет номер, заголовок, описание, автора и заметки существующей версии курса без отдельного изменения статуса публикации.");

        put(docs, "GET", "/api/v1/articles", "Статьи", "Получить список статей",
                "Возвращает статьи, при необходимости отфильтрованные по courseVersionId. Список отсортирован сервисным слоем согласно логике курса.");
        put(docs, "GET", "/api/v1/articles/{id}", "Статьи", "Получить статью по ID",
                "Возвращает данные статьи: версию курса, порядковый номер, заголовок, описание, ключ папки контента и публичность.");
        put(docs, "POST", "/api/v1/articles", "Статьи", "Создать статью",
                "Создает статью внутри версии курса. ordinal задает порядок показа, contentFolderKey указывает на папку или ключ статического контента.");
        put(docs, "PUT", "/api/v1/articles/{id}", "Статьи", "Обновить статью",
                "Изменяет версию курса, порядок, заголовок, описание, ключ контента и публичность существующей статьи.");
        put(docs, "DELETE", "/api/v1/articles/{id}", "Статьи", "Удалить статью",
                "Удаляет статью по идентификатору. Перед удалением проверьте связанные ассессменты, назначения статей и прогресс сотрудников.");

        put(docs, "GET", "/api/v1/memberships/departments", "Участники", "Найти участников департаментов",
                "Возвращает membership-записи департаментов с фильтрами по departmentId, personId, status и activeOnly. Подходит для поиска наставников, администраторов и других ролей на департаменте.");
        put(docs, "GET", "/api/v1/memberships/departments/{departmentId}", "Участники", "Получить участников департамента",
                "Возвращает активных участников конкретного департамента. Используется на странице управления составом департамента.");
        put(docs, "GET", "/api/v1/memberships/departments/memberships/{membershipId}", "Участники", "Получить membership департамента",
                "Возвращает одну membership-запись департамента по идентификатору, включая personId, роль, статус и заметки.");
        put(docs, "POST", "/api/v1/memberships/departments/{departmentId}", "Участники", "Добавить участника департамента",
                "Создает membership-запись человека на департаменте. В теле запроса передаются personId, числовая роль и необязательные заметки.");
        put(docs, "PUT", "/api/v1/memberships/departments/memberships/{membershipId}/status", "Участники", "Изменить статус участника департамента",
                "Обновляет только статус membership-записи департамента. Используется для активации, деактивации или перевода записи в другой жизненный статус.");
        put(docs, "PUT", "/api/v1/memberships/departments/memberships/{membershipId}", "Участники", "Обновить membership департамента",
                "Изменяет статус и заметки membership-записи департамента без смены привязанного человека и департамента.");
        put(docs, "GET", "/api/v1/memberships/teams", "Участники", "Найти участников команд",
                "Возвращает membership-записи учебных команд с фильтрами по teamId, personId, status и activeOnly. Обычно используется для списка сотрудников команды.");
        put(docs, "POST", "/api/v1/memberships/teams/{teamId}", "Участники", "Добавить участника команды",
                "Создает membership-запись человека в учебной команде. Роль определяет, является ли человек сотрудником или выполняет другую функцию в команде.");
        put(docs, "GET", "/api/v1/memberships/teams/{teamId}", "Участники", "Получить участников команды",
                "Возвращает активных участников указанной команды. Используется для управления сотрудниками и формирования выборок по результатам.");
        put(docs, "GET", "/api/v1/memberships/teams/memberships/{membershipId}", "Участники", "Получить membership команды",
                "Возвращает одну membership-запись команды по идентификатору, включая personId, роль, статус и заметки.");
        put(docs, "PUT", "/api/v1/memberships/teams/memberships/{membershipId}/status", "Участники", "Изменить статус участника команды",
                "Обновляет только статус membership-записи команды. Это позволяет временно отключить или восстановить участие человека в команде.");
        put(docs, "PUT", "/api/v1/memberships/teams/memberships/{membershipId}", "Участники", "Обновить membership команды",
                "Изменяет статус и заметки membership-записи команды без изменения связей teamId и personId.");
        put(docs, "GET", "/api/v1/memberships/skills", "Участники", "Найти участников навыков",
                "Возвращает membership-записи навыков с фильтрами по skillId, personId, status и activeOnly. Используется для наставников и ответственных по навыку.");
        put(docs, "GET", "/api/v1/memberships/skills/{skillId}", "Участники", "Получить участников навыка",
                "Возвращает активных участников выбранного навыка. Эти записи участвуют в настройке нагрузки наставников.");
        put(docs, "GET", "/api/v1/memberships/skills/memberships/{membershipId}", "Участники", "Получить membership навыка",
                "Возвращает одну membership-запись навыка по идентификатору.");
        put(docs, "POST", "/api/v1/memberships/skills/{skillId}", "Участники", "Добавить участника навыка",
                "Создает membership-запись человека по навыку. В теле запроса указываются personId, роль участника и необязательные заметки.");
        put(docs, "PUT", "/api/v1/memberships/skills/memberships/{membershipId}/status", "Участники", "Изменить статус участника навыка",
                "Обновляет только статус membership-записи навыка. Подходит для активации и деактивации наставника по навыку.");
        put(docs, "PUT", "/api/v1/memberships/skills/memberships/{membershipId}", "Участники", "Обновить membership навыка",
                "Изменяет статус и заметки membership-записи навыка без смены навыка и человека.");

        put(docs, "GET", "/api/v1/mentoring/load-types", "Нагрузка наставников", "Получить типы нагрузки наставников",
                "Возвращает справочник типов нагрузки, например теория, практика или воркшоп. Типы используются при создании наставнических назначений.");
        put(docs, "GET", "/api/v1/mentoring/load-types/{loadTypeId}", "Нагрузка наставников", "Получить тип нагрузки",
                "Возвращает один тип нагрузки наставников по идентификатору.");
        put(docs, "POST", "/api/v1/mentoring/load-types", "Нагрузка наставников", "Создать тип нагрузки",
                "Создает новый тип нагрузки наставников с названием и описанием. После создания его можно назначать skill membership-записям.");
        put(docs, "PUT", "/api/v1/mentoring/load-types/{loadTypeId}", "Нагрузка наставников", "Обновить тип нагрузки",
                "Изменяет название и описание существующего типа нагрузки наставников.");
        put(docs, "GET", "/api/v1/mentoring/skill-load-types", "Нагрузка наставников", "Найти типы нагрузки по навыкам",
                "Возвращает связи skillMembershipId и mentoringLoadTypeId. Фильтры позволяют найти, какие виды нагрузки разрешены конкретному наставнику по навыку.");
        put(docs, "POST", "/api/v1/mentoring/skill-memberships/{skillMembershipId}/load-types", "Нагрузка наставников", "Добавить тип нагрузки наставнику",
                "Создает связь между membership-записью наставника по навыку и типом нагрузки. Используется перед формированием конкретных назначений на команды.");
        put(docs, "PUT", "/api/v1/mentoring/skill-load-types/{skillLoadTypeId}/status", "Нагрузка наставников", "Изменить статус типа нагрузки по навыку",
                "Обновляет статус связи наставника с типом нагрузки. Позволяет временно отключить конкретный вид нагрузки без удаления записи.");
        put(docs, "PUT", "/api/v1/mentoring/skill-load-types/{skillLoadTypeId}", "Нагрузка наставников", "Обновить тип нагрузки по навыку",
                "Изменяет статус и заметки связи skillMembershipId с mentoringLoadTypeId.");
        put(docs, "GET", "/api/v1/mentoring/assignments", "Нагрузка наставников", "Найти наставнические назначения",
                "Возвращает назначения наставников с фильтрами по команде, skillMembershipId, версии курса, типу нагрузки и статусу. Это основной список нагрузки наставников.");
        put(docs, "GET", "/api/v1/mentoring/assignments/{id}", "Нагрузка наставников", "Получить наставническое назначение",
                "Возвращает одно наставническое назначение по идентификатору, включая команду, курс, период, плановый год, часы и статус.");
        put(docs, "POST", "/api/v1/mentoring/assignments", "Нагрузка наставников", "Создать наставническое назначение",
                "Создает назначение наставника на команду, навык, тип нагрузки и версию курса. Параметры period, planYear и hoursPerWeek описывают учебный период.");
        put(docs, "PUT", "/api/v1/mentoring/assignments/{assignmentId}", "Нагрузка наставников", "Обновить наставническое назначение",
                "Изменяет состав, курс, период, часы, статус и заметки существующего наставнического назначения.");
        put(docs, "PUT", "/api/v1/mentoring/assignments/{assignmentId}/status", "Нагрузка наставников", "Изменить статус назначения",
                "Обновляет только статус наставнического назначения. Используется для перевода нагрузки между черновиком, активным и закрытым состояниями.");
        put(docs, "GET", "/api/v1/mentoring/enrollments", "Нагрузка наставников", "Найти enrollments сотрудников",
                "Возвращает связи сотрудников команды с наставническими назначениями. Фильтры доступны по assignment, teamMembershipId, teamId и status.");
        put(docs, "POST", "/api/v1/mentoring/assignments/{assignmentId}/enrollments", "Нагрузка наставников", "Добавить enrollment сотрудника",
                "Создает связь между наставническим назначением и membership-записью сотрудника в команде. Через эту связь учитываются статьи, ассессменты и прогресс.");
        put(docs, "PUT", "/api/v1/mentoring/enrollments/{enrollmentId}/status", "Нагрузка наставников", "Изменить статус enrollment",
                "Обновляет статус связи сотрудника с наставническим назначением. Позволяет закрывать или восстанавливать участие сотрудника в курсе.");
        put(docs, "GET", "/api/v1/mentoring/article-assignments", "Нагрузка наставников", "Найти назначения статей",
                "Возвращает связи статей с наставническими назначениями. Можно фильтровать по mentoringAssignmentId и courseArticleId.");
        put(docs, "POST", "/api/v1/mentoring/assignments/{assignmentId}/article-assignments", "Нагрузка наставников", "Назначить статью команде",
                "Создает назначение статьи внутри наставнического assignment. В теле задаются сроки доступности, обязательность, минимальный прогресс и статус.");
        put(docs, "PUT", "/api/v1/mentoring/article-assignments/{articleAssignmentId}", "Нагрузка наставников", "Обновить назначение статьи",
                "Изменяет статью, сроки, обязательность, минимальный процент прогресса и статус существующего назначения статьи.");
        put(docs, "PUT", "/api/v1/mentoring/article-assignments/{articleAssignmentId}/status", "Нагрузка наставников", "Изменить статус назначения статьи",
                "Обновляет только статус назначения статьи. Используйте для публикации, закрытия или отключения статьи для сотрудников.");
        put(docs, "GET", "/api/v1/mentoring/article-progress", "Нагрузка наставников", "Получить прогресс по статьям",
                "Возвращает прогресс сотрудников по назначенным статьям. Можно фильтровать по articleAssignmentId и mentoringAssignmentEnrollmentId.");
        put(docs, "POST", "/api/v1/mentoring/article-assignments/{articleAssignmentId}/progress", "Нагрузка наставников", "Обновить прогресс сотрудника",
                "Создает или обновляет прогресс сотрудника по статье: процент прохождения, статус, источник завершения, позицию просмотра и затраченное время.");

        put(docs, "GET", "/api/v1/assessments", "Ассессменты", "Получить список ассессментов",
                "Возвращает все ассессменты с названием, описанием, длительностью, лимитом попыток и количеством вопросов.");
        put(docs, "GET", "/api/v1/assessments/{id}", "Ассессменты", "Получить ассессмент по ID",
                "Возвращает карточку ассессмента по идентификатору. Не включает полный список вопросов, для вопросов используется отдельный API.");
        put(docs, "POST", "/api/v1/assessments", "Ассессменты", "Создать ассессмент",
                "Создает ассессмент с параметрами времени, попыток, количества вопросов и необязательными правилами выбора вопросов по статьям и типам.");
        put(docs, "PUT", "/api/v1/assessments/{id}", "Ассессменты", "Обновить ассессмент",
                "Изменяет только название, описание, длительность, лимит попыток и количество вопросов. Правила выбора изменяются исключительно отдельной операцией selection-rules.");
        put(docs, "GET", "/api/v1/assessments/{assessmentId}/selection-rules", "Ассессменты", "Получить правила выбора вопросов",
                "Возвращает правила, по которым ассессмент набирает вопросы из статей: общее число, текстовые, одиночные и множественные варианты.");
        put(docs, "PUT", "/api/v1/assessments/{assessmentId}/selection-rules", "Ассессменты", "Заменить правила выбора вопросов",
                "Полностью заменяет набор правил выбора вопросов для ассессмента. Сумма лимитов по типам не должна превышать questionCount правила.");
        put(docs, "GET", "/api/v1/assessments/assignments", "Ассессменты", "Найти назначения ассессментов",
                "Возвращает назначения ассессментов с фильтрами по assessmentId, courseVersionId и courseArticleId. Назначение определяет доступность ассессмента сотрудникам.");
        put(docs, "GET", "/api/v1/assessments/assignments/{assignmentId}", "Ассессменты", "Получить назначение ассессмента",
                "Возвращает одно назначение ассессмента по идентификатору, включая область назначения, сроки доступности и статус.");
        put(docs, "POST", "/api/v1/assessments/{assessmentId}/assignments", "Ассессменты", "Назначить ассессмент",
                "Создает назначение ассессмента на версию курса или конкретную статью. В теле задаются scope, сроки availableFromUtc/availableUntilUtc и статус.");
        put(docs, "PUT", "/api/v1/assessments/assignments/{assignmentId}", "Ассессменты", "Обновить назначение ассессмента",
                "Изменяет область, сроки и статус существующего назначения ассессмента.");
        put(docs, "PUT", "/api/v1/assessments/assignments/{assignmentId}/status", "Ассессменты", "Изменить статус назначения ассессмента",
                "Обновляет только статус назначения ассессмента. Позволяет публиковать, закрывать или отключать доступ к ассессменту.");
        put(docs, "GET", "/api/v1/assessments/attempts", "Ассессменты", "Найти попытки ассессментов",
                "Возвращает попытки прохождения с фильтрами по assessmentAssignmentId и personId. Используется для просмотра истории прохождений.");
        put(docs, "GET", "/api/v1/assessments/attempts/{attemptId}", "Ассессменты", "Получить попытку ассессмента",
                "Возвращает одну попытку ассессмента по идентификатору: сотрудник, назначение, статус, баллы и временные метки.");
        put(docs, "POST", "/api/v1/assessments/assignments/{assignmentId}/attempts", "Ассессменты", "Начать попытку ассессмента",
                "Создает попытку прохождения по назначению ассессмента для указанного personId. При необходимости связывает попытку с enrollment по нагрузке наставников.");
        put(docs, "GET", "/api/v1/assessments/attempts/{attemptId}/responses", "Ассессменты", "Получить ответы попытки",
                "Возвращает все ответы, сохраненные в рамках конкретной попытки ассессмента.");
        put(docs, "POST", "/api/v1/assessments/attempts/{attemptId}/responses", "Ассессменты", "Сохранить ответ на вопрос",
                "Сохраняет текстовый ответ или выбранные варианты по одному вопросу. Правильность и начисленные баллы вычисляет только сервер.");
        put(docs, "GET", "/api/v1/assessments/responses/{responseId}/selected-options", "Ассессменты", "Получить выбранные варианты ответа",
                "Возвращает варианты ответа, выбранные пользователем для конкретного responseId. Применяется для вопросов с одним или несколькими вариантами.");
        put(docs, "POST", "/api/v1/assessments/attempts/{attemptId}/complete", "Ассессменты", "Завершить попытку ассессмента",
                "Закрывает активную попытку; итоговый балл и статус вычисляет сервер по сохраненным ответам. Повторное завершение отклоняется.");

        put(docs, "GET", "/api/v1/questions", "Вопросы", "Получить вопросы ассессмента",
                "Возвращает вопросы, принадлежащие assessmentId. Используется на странице редактирования ассессмента и при проверке наполнения тематических правил.");
        put(docs, "GET", "/api/v1/questions/{questionId}", "Вопросы", "Получить вопрос по ID",
                "Возвращает один вопрос ассессмента: тип, текст, баллы, порядок, правильный текстовый ответ, активность и привязку к статье.");
        put(docs, "GET", "/api/v1/questions/{questionId}/options", "Вопросы", "Получить варианты вопроса",
                "Возвращает варианты ответа для вопроса, отсортированные по ordinal. Используется для вопросов с одним или несколькими вариантами.");
        put(docs, "POST", "/api/v1/questions/import", "Вопросы", "Импортировать вопросы из DOCX",
                "Принимает multipart/form-data с файлом .docx, assessmentId и необязательным courseArticleId. Парсер создает вопросы и варианты ответов по поддерживаемому Word-формату.");
        put(docs, "POST", "/api/v1/questions", "Вопросы", "Создать вопрос",
                "Создает вопрос в ассессменте с типом, текстом, баллами, порядком, правильным ответом и необязательной привязкой к статье для тематической выборки.");
        put(docs, "PUT", "/api/v1/questions/{questionId}", "Вопросы", "Обновить вопрос",
                "Изменяет тип, текст, баллы, порядок, правильный ответ, активность и привязку вопроса к статье.");
        put(docs, "GET", "/api/v1/questions/options/{optionId}", "Вопросы", "Получить вариант ответа",
                "Возвращает один вариант ответа по идентификатору, включая текст, порядок и признак правильности.");
        put(docs, "POST", "/api/v1/questions/{questionId}/options", "Вопросы", "Добавить вариант ответа",
                "Создает вариант ответа для вопроса. ordinal определяет порядок отображения, correct указывает, является ли вариант правильным.");
        put(docs, "PUT", "/api/v1/questions/options/{optionId}", "Вопросы", "Обновить вариант ответа",
                "Изменяет текст, порядок и признак правильности существующего варианта ответа.");
        put(docs, "PUT", "/api/v1/questions/{questionId}/active", "Вопросы", "Изменить активность вопроса",
                "Включает или отключает вопрос. Неактивные вопросы не должны попадать в случайную выборку при старте попытки.");

        put(docs, "GET", "/api/v1/public/learning/skills/{skillId}", "Публичное обучение", "Получить публичный навык",
                "Возвращает краткую информацию о навыке для учебного frontend-сценария: идентификатор, название и описание.");
        put(docs, "GET", "/api/v1/public/learning/skills/{skillId}/articles", "Публичное обучение", "Получить публичные статьи навыка",
                "Возвращает опубликованные и публично видимые статьи по всем опубликованным версиям курсов выбранного навыка.");
        put(docs, "GET", "/api/v1/public/learning/articles/{articleId}", "Публичное обучение", "Получить публичную статью",
                "Возвращает данные статьи только если статья, версия курса и шаблон курса публично доступны и опубликованы.");
        put(docs, "GET", "/api/v1/public/learning/articles/{articleId}/assessments", "Публичное обучение", "Получить доступные ассессменты статьи",
                "Возвращает активные ассессменты, назначенные на статью и доступные в текущий момент времени.");
        put(docs, "GET", "/api/v1/public/learning/assessments/{assessmentId}", "Публичное обучение", "Получить метаданные ассессмента",
                "Без побочных эффектов возвращает карточку ассессмента, attemptsRemaining и canResume. Не создает и не возобновляет попытку.");
        put(docs, "POST", "/api/v1/public/learning/assessment-assignments/{assignmentId}/attempts/start", "Публичное обучение", "Начать или продолжить попытку",
                "Единственная операция старта: создает новую попытку или возвращает незавершенную попытку текущего пользователя. Вопросы выбираются случайно с учетом правил ассессмента.");
        put(docs, "POST", "/api/v1/public/learning/attempts/{attemptId}/submit", "Публичное обучение", "Отправить ответы попытки",
                "Сохраняет ответы текущего пользователя в уже созданную попытку, рассчитывает правильность и завершает попытку с итоговым баллом.");

        put(docs, "GET", "/api/v1/results/mentor/skills", "Результаты", "Получить навыки наставника",
                "Возвращает навыки, где текущий пользователь является наставником. JWT пользователя используется для определения personId.");
        put(docs, "GET", "/api/v1/results/mentor/articles", "Результаты", "Получить статьи для отчета",
                "Возвращает статьи выбранного skillId по всем версиям курсов. Используется как следующий фильтр в цепочке отчетов наставника.");
        put(docs, "GET", "/api/v1/results/mentor/assessments", "Результаты", "Получить ассессменты по статье",
                "Возвращает ассессменты, назначенные на articleId. Список используется для фильтрации результатов по конкретному ассессменту.");
        put(docs, "GET", "/api/v1/results/mentor/teams", "Результаты", "Получить команды по ассессменту",
                "Возвращает команды, которые связаны с выбранным assessmentId через назначения, нагрузку наставников или фактические попытки сотрудников.");
        put(docs, "GET", "/api/v1/results/mentor/employees", "Результаты", "Получить сотрудников команды",
                "Возвращает сотрудников активной team membership-записи для выбранной команды. Используется для фильтрации отчета по сотруднику.");
        put(docs, "GET", "/api/v1/results/mentor/data", "Результаты", "Получить данные отчета",
                "Возвращает статистику и детализацию ответов с фильтрами по skillId, articleId, assessmentId, teamId и employeeId. В ответ входят процент правильных ответов и список вопросов с ответами.");

        return docs;
    }

    private static void put(Map<OperationKey, OperationDoc> docs,
                            String method,
                            String path,
                            String tag,
                            String summary,
                            String description) {
        docs.put(new OperationKey(method, path), new OperationDoc(tag, summary, description));
    }

    private record OperationKey(String method, String path) {
    }

    private record OperationDoc(String tag, String summary, String description) {
    }
}
