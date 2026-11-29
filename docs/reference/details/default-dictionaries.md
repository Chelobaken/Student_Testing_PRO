# Начальные справочники DataLoader

Эти значения создаются текущим `DataLoader` при включённом seed. Они являются начальными данными, а не обязательно закрытыми enum системы.

## Роли

```text
USER
EMPLOYEE
MENTOR
ADMIN
```

## Permissions

```text
users.read
users.write
roles.manage
people.read
people.write
org.manage
courses.manage
mentoring.manage
tests.manage
questions.manage
tests.take
articles.read
```

## Mentoring load types

```text
Article
Practice
Laboratory
```

## Demo accounts

При локальном demo seed создаются известные тестовые аккаунты, включая `employee`, `mentor`, `admin` и дополнительные employee/mentor users. Эти данные предназначены для local/demo environment и не должны считаться production defaults.

Полный lifecycle DataLoader описан в [Deployment: first start/bootstrap](../../deployment/details/first-start-and-bootstrap.md).
