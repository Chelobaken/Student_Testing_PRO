# Backend recommendations — Stage 26 update

**Date:** 29.09.2026

## BE-PERF-01 — Aggregated employee learning context endpoint

**Priority:** P2  
**Status:** OPEN  
**Related frontend item:** FE-PERF-01

### Problem

The current employee frontend must reconstruct one learning context from several resource families:

```text
team memberships
teams
departments
mentoring assignments
mentoring enrollments
skill memberships
skills
```

This produces a fan-out request graph whose size grows with the number of employee relations.

Stage 26 removes duplicate frontend reads and shortens the critical path, but it cannot remove the fundamental REST fan-out without changing the backend contract.

### Recommendation

Add a dedicated read-only aggregated endpoint for the current employee's learning context.

Example shape only:

```text
GET /api/v1/public/learning/context
```

The exact route can follow the project's existing API conventions.

Prefer deriving the current person/security scope from the authenticated session where possible rather than accepting an arbitrary person ID from the client.

### Minimum response

The aggregate should return only entities relevant to the authenticated employee's active learning context, for example:

```json
{
  "memberships": [],
  "teams": [],
  "departments": [],
  "assignments": [],
  "enrollments": [],
  "skillMemberships": [],
  "skills": []
}
```

A more compact DTO is acceptable if the frontend does not need full source entities.

### Security requirements

The endpoint must perform server-side object-level filtering.

It must not be implemented as:

```text
load every team
load every skill
load every department
then filter in the browser
```

The authenticated employee must receive only data reachable through their active memberships/enrollments.

The endpoint must preserve the same effective rules currently used by the frontend:

- active employee team membership;
- active mentoring assignment;
- active/non-removed enrollment;
- only related skill membership/skill/department/team data.

### Performance target

Request count for loading the employee learning context should be bounded:

```text
O(1) HTTP requests
```

with respect to the number of teams/skills.

Database implementation may still use multiple queries internally, but should avoid per-row query loops where practical.

### Consistency

The response should be suitable for short-lived frontend caching.

If the backend already exposes revision/version or updated timestamps for relevant relations, they can be included, but this is optional.

### Testing

Add backend tests for:

1. employee receives only own active context;
2. inactive/removed memberships are excluded;
3. inactive assignments are excluded;
4. removed/inactive enrollments are excluded;
5. unrelated teams/skills are not leaked;
6. multiple teams/skills are aggregated correctly;
7. empty employee context returns an empty successful response rather than requiring multiple 404-driven probes.

### Acceptance condition

BE-PERF-01 is complete when the frontend can obtain its complete employee learning context without graph traversal across multiple resource endpoints.
