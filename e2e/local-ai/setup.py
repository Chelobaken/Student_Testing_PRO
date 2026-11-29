"""Подготовка стенда для сценариев своего ИИ (запускается один раз, повторный запуск ничего не дублирует).

Создаёт тестового сотрудника в команде PI-201, вопросы со свободным ответом, ассессмент «AI local test»
и статью с этим ассессментом. Для создания сотрудника на время запуска нужна открытая регистрация:
APP_PUBLIC_REGISTRATION_ENABLED=true docker compose up -d backend
после — верните как было: docker compose up -d backend
"""
import json
import secrets

from common import (ADMIN, CASES, TEAM_ID, ARTICLE_TITLE, OUT, EMPLOYEE_FILE, SKILL_ID, SKILL_MEMBERSHIP_ID, MENTOR,
                    MENTORING_ASSIGNMENT_ID, ASSESSMENT_TITLE, TOPIC_ID, Api, ensure_stand)

EMPLOYEE_LOGIN = "aitester"


def ensure_employee(admin: Api):
    OUT.mkdir(exist_ok=True)
    users = {u["login"]: u for u in admin.get("/users")}
    if EMPLOYEE_LOGIN not in users:
        password = secrets.token_urlsafe(9)
        r = admin.client.post("/auth/register", json={"login": EMPLOYEE_LOGIN, "password": password})
        if r.status_code == 403:
            raise SystemExit("Регистрация закрыта — откройте её на время setup (см. описание в начале файла).")
        r.raise_for_status()
        EMPLOYEE_FILE.write_text(json.dumps({"login": EMPLOYEE_LOGIN, "password": password}), encoding="utf-8")
        users = {u["login"]: u for u in admin.get("/users")}
    elif not EMPLOYEE_FILE.exists():
        print(f"Сотрудник {EMPLOYEE_LOGIN} уже есть, но пароля нет в {EMPLOYEE_FILE} — задайте ST_AI_EMPLOYEE_PASSWORD.")
    user = users[EMPLOYEE_LOGIN]
    if not user.get("personId"):
        person = admin.post("/users/people", {"firstName": "Тестовый", "lastName": "Сотрудник ИИ",
                                              "email": f"{EMPLOYEE_LOGIN}@example.local"})
        admin.put(f"/users/{user['id']}/person", {"personId": person["id"]})
        user = admin.get(f"/users/{user['id']}")
    roles = {r["name"]: r["id"] for r in admin.get("/roles")}
    admin.put(f"/users/{user['id']}/roles", {"roleIds": [roles["EMPLOYEE"]]})
    members = admin.get(f"/memberships/teams/{TEAM_ID}")
    if not any(m.get("personId") == user["personId"] for m in members):
        admin.post(f"/memberships/teams/{TEAM_ID}", {"personId": user["personId"], "role": 1, "notes": "Сценарии ИИ"})
    print("сотрудник:", EMPLOYEE_LOGIN)


def ensure_assessment_and_article(mentor: Api):
    tests = {t["title"]: t for t in mentor.get("/assessments", skillId=SKILL_ID)}
    test = tests.get(ASSESSMENT_TITLE)
    if test is None:
        count = len(CASES["questions"])
        test = mentor.post("/assessments", {
            "title": ASSESSMENT_TITLE, "attemptsAllowed": 1000, "questionCount": count, "showAiFeedback": True,
            "selectionRules": [{"courseArticleId": None, "topicId": TOPIC_ID, "questionCount": count,
                                "textQuestionCount": count, "singleAnswerQuestionCount": 0,
                                "multipleAnswerQuestionCount": 0, "matchingQuestionCount": 0, "ordinal": 1}],
        })
    articles = {l["title"]: l for l in mentor.get("/articles", skillMembershipId=SKILL_MEMBERSHIP_ID)}
    article = articles.get(ARTICLE_TITLE)
    if article is None:
        any_article = next(iter(articles.values()))
        article = mentor.post("/articles", {
            "skillId": SKILL_ID, "skillMembershipId": any_article["skillMembershipId"],
            "courseVersionId": any_article["courseVersionId"], "ordinal": 900, "title": ARTICLE_TITLE,
            "description": "Сценарии собственных моделей ИИ", "contentFolderKey": "ai-local-test",
            "linkedAssessmentId": test["id"], "publicVisible": True,
        })
    links = mentor.get("/mentoring/article-assignments", mentoringAssignmentId=MENTORING_ASSIGNMENT_ID)
    link = next((l for l in links if l["courseArticleId"] == article["id"]), None)
    if link is None:
        link = mentor.post(f"/mentoring/assignments/{MENTORING_ASSIGNMENT_ID}/article-assignments",
                            {"courseArticleId": article["id"], "required": False, "minProgressPercent": 0, "status": 1})
    if link["status"] != 1:
        mentor.put(f"/mentoring/article-assignments/{link['id']}/status", {"status": 1})
    print("ассессмент:", test["id"], "статья:", article["id"])


if __name__ == "__main__":
    admin, mentor = Api(*ADMIN), Api(*MENTOR)
    ensure_employee(admin)
    try:
        ensure_stand(mentor)
    except SystemExit:
        pass  # ассессмента/статьи ещё нет — вопросы уже созданы, создаём остальное ниже
    ensure_assessment_and_article(mentor)
    ensure_stand(mentor)
    print("Готово.")
