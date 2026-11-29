CREATE EXTENSION IF NOT EXISTS citext;

CREATE TABLE IF NOT EXISTS "DepartmentSkills" (
                                                 "Id" serial PRIMARY KEY,
                                                 "DepartmentId" integer NOT NULL REFERENCES "Departments" ("Id") ON DELETE CASCADE,
    "SkillId" integer NOT NULL REFERENCES "Skills" ("Id") ON DELETE CASCADE
    );

CREATE UNIQUE INDEX IF NOT EXISTS "IX_DepartmentSkills_Department_Skill"
    ON "DepartmentSkills" ("DepartmentId", "SkillId");

CREATE TABLE IF NOT EXISTS "ArticleTopics" (
                                               "Id" serial PRIMARY KEY,
                                               "CourseArticleId" integer NOT NULL REFERENCES "CourseArticles" ("Id") ON DELETE CASCADE,
    "Ordinal" integer NOT NULL DEFAULT 1 CHECK ("Ordinal" >= 1),
    "Name" varchar(200) NOT NULL,
    "Description" varchar(2000)
    );

ALTER TABLE "ArticleTopics"
    ADD COLUMN IF NOT EXISTS "SkillId" integer;

ALTER TABLE "ArticleTopics"
    ADD COLUMN IF NOT EXISTS "SkillMembershipId" integer;

UPDATE "ArticleTopics" topic
SET "SkillId" = course_template."SkillId"
    FROM "CourseArticles" article
JOIN "CourseVersions" course_version
ON course_version."Id" = article."CourseVersionId"
    JOIN "CourseTemplates" course_template
    ON course_template."Id" = course_version."CourseTemplateId"
WHERE topic."SkillId" IS NULL
  AND topic."CourseArticleId" = article."Id";

WITH normalized_topic_ordinals AS (
    SELECT topic."Id",
           row_number() OVER (
               PARTITION BY topic."SkillId"
               ORDER BY topic."Ordinal", topic."Id"
           ) AS new_ordinal
    FROM "ArticleTopics" topic
    WHERE topic."SkillId" IS NOT NULL
)
UPDATE "ArticleTopics" topic
SET "Ordinal" = normalized_topic_ordinals.new_ordinal
    FROM normalized_topic_ordinals
WHERE topic."Id" = normalized_topic_ordinals."Id"
  AND topic."Ordinal" <> normalized_topic_ordinals.new_ordinal;

ALTER TABLE "ArticleTopics"
    ALTER COLUMN "CourseArticleId" DROP NOT NULL;

ALTER TABLE "ArticleTopics"
    ALTER COLUMN "SkillId" SET NOT NULL;

ALTER TABLE "ArticleTopics"
DROP CONSTRAINT IF EXISTS "FK_ArticleTopics_Skills";

ALTER TABLE "ArticleTopics"
    ADD CONSTRAINT "FK_ArticleTopics_Skills"
        FOREIGN KEY ("SkillId") REFERENCES "Skills" ("Id") ON DELETE CASCADE;

ALTER TABLE "ArticleTopics"
DROP CONSTRAINT IF EXISTS "FK_ArticleTopics_SkillMemberships";

ALTER TABLE "ArticleTopics"
    ADD CONSTRAINT "FK_ArticleTopics_SkillMemberships"
        FOREIGN KEY ("SkillMembershipId") REFERENCES "SkillMemberships" ("Id") ON DELETE CASCADE;

CREATE INDEX IF NOT EXISTS "IX_ArticleTopics_CourseArticleId"
    ON "ArticleTopics" ("CourseArticleId");

CREATE INDEX IF NOT EXISTS "IX_ArticleTopics_SkillId"
    ON "ArticleTopics" ("SkillId");

CREATE INDEX IF NOT EXISTS "IX_ArticleTopics_SkillMembershipId"
    ON "ArticleTopics" ("SkillMembershipId");

DROP INDEX IF EXISTS "IX_ArticleTopics_Article_Ordinal";
DROP INDEX IF EXISTS "IX_ArticleTopics_Skill_Ordinal";

CREATE UNIQUE INDEX IF NOT EXISTS "IX_ArticleTopics_Article_Ordinal"
    ON "ArticleTopics" ("CourseArticleId", "Ordinal")
    WHERE "CourseArticleId" IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS "IX_ArticleTopics_SkillMembership_Ordinal"
    ON "ArticleTopics" ("SkillMembershipId", "Ordinal")
    WHERE "SkillMembershipId" IS NOT NULL;

ALTER TABLE "AssessmentQuestions"
    ADD COLUMN IF NOT EXISTS "CourseArticleId" integer;

ALTER TABLE "AssessmentQuestions"
    ADD COLUMN IF NOT EXISTS "TopicId" integer;

ALTER TABLE "AssessmentQuestions"
ALTER COLUMN "CorrectAnswer" TYPE varchar(4000);

ALTER TABLE "AssessmentQuestions"
    ALTER COLUMN "AssessmentId" DROP NOT NULL;

CREATE TABLE IF NOT EXISTS "AssessmentQuestionSelectionRules" (
                                                            "Id" bigserial PRIMARY KEY,
                                                            "AssessmentId" integer NOT NULL REFERENCES "Assessments" ("Id") ON DELETE CASCADE,
    "CourseArticleId" integer REFERENCES "CourseArticles" ("Id") ON DELETE RESTRICT,
    "TopicId" integer,
    "QuestionCount" integer NOT NULL DEFAULT 1 CHECK ("QuestionCount" >= 1),
    "TextQuestionCount" integer NOT NULL DEFAULT 0,
    "SingleAnswerQuestionCount" integer NOT NULL DEFAULT 0,
    "MultipleAnswerQuestionCount" integer NOT NULL DEFAULT 0,
    "MatchingQuestionCount" integer NOT NULL DEFAULT 0,
    "Ordinal" integer NOT NULL DEFAULT 1 CHECK ("Ordinal" >= 1),
    CONSTRAINT "CK_AssessmentQuestionSelectionRules_TypeCounts" CHECK (
                                                                    "TextQuestionCount" >= 0
                                                                    AND "SingleAnswerQuestionCount" >= 0
                                                                    AND "MultipleAnswerQuestionCount" >= 0
                                                                    AND "MatchingQuestionCount" >= 0
                                                                    AND ("TextQuestionCount" + "SingleAnswerQuestionCount" + "MultipleAnswerQuestionCount" + "MatchingQuestionCount") <= "QuestionCount"
    )
    );


ALTER TABLE "AssessmentQuestionSelectionRules"
    ADD COLUMN IF NOT EXISTS "MatchingQuestionCount" integer NOT NULL DEFAULT 0;

ALTER TABLE "AssessmentQuestionSelectionRules"
DROP CONSTRAINT IF EXISTS "CK_AssessmentQuestionSelectionRules_TypeCounts";

ALTER TABLE "AssessmentQuestionSelectionRules"
    ADD CONSTRAINT "CK_AssessmentQuestionSelectionRules_TypeCounts" CHECK (
        "TextQuestionCount" >= 0
            AND "SingleAnswerQuestionCount" >= 0
            AND "MultipleAnswerQuestionCount" >= 0
            AND "MatchingQuestionCount" >= 0
            AND ("TextQuestionCount" + "SingleAnswerQuestionCount" + "MultipleAnswerQuestionCount" + "MatchingQuestionCount") <= "QuestionCount"
        );

ALTER TABLE "AssessmentQuestionSelectionRules"
    ADD COLUMN IF NOT EXISTS "TopicId" integer;

ALTER TABLE "AssessmentQuestionSelectionRules"
    ALTER COLUMN "CourseArticleId" DROP NOT NULL;

ALTER TABLE "CourseArticles"
    ADD COLUMN IF NOT EXISTS "SkillId" integer;

ALTER TABLE "CourseArticles"
    ADD COLUMN IF NOT EXISTS "SkillMembershipId" integer;

UPDATE "CourseArticles" article
SET "SkillId" = course_template."SkillId"
    FROM "CourseVersions" course_version
JOIN "CourseTemplates" course_template
ON course_template."Id" = course_version."CourseTemplateId"
WHERE article."SkillId" IS NULL
  AND article."CourseVersionId" = course_version."Id";

UPDATE "CourseArticles" article
SET "SkillMembershipId" = membership."Id"
    FROM "CourseVersions" course_version
JOIN "CourseTemplates" course_template
ON course_template."Id" = course_version."CourseTemplateId"
    JOIN "SkillMemberships" membership
    ON membership."SkillId" = course_template."SkillId"
    AND membership."PersonId" = course_template."AuthorPersonId"
    AND membership."Role" = 1
    AND membership."RemovedAtUtc" IS NULL
WHERE article."SkillMembershipId" IS NULL
  AND article."CourseVersionId" = course_version."Id"
  -- У шаблона может быть несколько версий с одинаковыми номерами статей:
  -- занятое место (membership, ordinal) не перезаписываем, иначе падает уникальный индекс.
  AND NOT EXISTS (
      SELECT 1 FROM "CourseArticles" taken
      WHERE taken."SkillMembershipId" = membership."Id"
        AND taken."Ordinal" = article."Ordinal"
  );

ALTER TABLE "CourseArticles"
    ALTER COLUMN "CourseVersionId" DROP NOT NULL;

ALTER TABLE "CourseArticles"
DROP CONSTRAINT IF EXISTS "FK_CourseArticles_Skills";

ALTER TABLE "CourseArticles"
    ADD CONSTRAINT "FK_CourseArticles_Skills"
        FOREIGN KEY ("SkillId") REFERENCES "Skills" ("Id") ON DELETE CASCADE;

ALTER TABLE "CourseArticles"
DROP CONSTRAINT IF EXISTS "FK_CourseArticles_SkillMemberships";

ALTER TABLE "CourseArticles"
    ADD CONSTRAINT "FK_CourseArticles_SkillMemberships"
        FOREIGN KEY ("SkillMembershipId") REFERENCES "SkillMemberships" ("Id") ON DELETE CASCADE;

CREATE INDEX IF NOT EXISTS "IX_CourseArticles_SkillId"
    ON "CourseArticles" ("SkillId");

CREATE INDEX IF NOT EXISTS "IX_CourseArticles_SkillMembershipId"
    ON "CourseArticles" ("SkillMembershipId");

CREATE UNIQUE INDEX IF NOT EXISTS "IX_CourseArticles_SkillMembership_Ordinal"
    ON "CourseArticles" ("SkillMembershipId", "Ordinal")
    WHERE "SkillMembershipId" IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS "IX_CourseArticles_CourseVersion_Ordinal"
    ON "CourseArticles" ("CourseVersionId", "Ordinal")
    WHERE "CourseVersionId" IS NOT NULL;

ALTER TABLE "CourseArticles"
    ADD COLUMN IF NOT EXISTS "LinkedAssessmentId" integer REFERENCES "Assessments" ("Id") ON DELETE SET NULL;

CREATE TABLE IF NOT EXISTS "ArticleAssessmentLinks" (
                                                  "Id" serial PRIMARY KEY,
                                                  "CourseArticleId" integer NOT NULL REFERENCES "CourseArticles" ("Id") ON DELETE CASCADE,
    "AssessmentId" integer NOT NULL REFERENCES "Assessments" ("Id") ON DELETE CASCADE
    );

CREATE UNIQUE INDEX IF NOT EXISTS "IX_ArticleAssessmentLinks_Article_Assessment"
    ON "ArticleAssessmentLinks" ("CourseArticleId", "AssessmentId");

CREATE INDEX IF NOT EXISTS "IX_ArticleAssessmentLinks_AssessmentId"
    ON "ArticleAssessmentLinks" ("AssessmentId");

INSERT INTO "ArticleAssessmentLinks" ("CourseArticleId", "AssessmentId")
SELECT article."Id", article."LinkedAssessmentId"
FROM "CourseArticles" article
WHERE article."LinkedAssessmentId" IS NOT NULL
  AND NOT EXISTS (
    SELECT 1
    FROM "ArticleAssessmentLinks" link
    WHERE link."CourseArticleId" = article."Id"
      AND link."AssessmentId" = article."LinkedAssessmentId"
);

INSERT INTO "ArticleAssessmentLinks" ("CourseArticleId", "AssessmentId")
SELECT assignment."CourseArticleId", assignment."AssessmentId"
FROM "AssessmentAssignments" assignment
WHERE assignment."CourseArticleId" IS NOT NULL
  AND NOT EXISTS (
    SELECT 1
    FROM "ArticleAssessmentLinks" link
    WHERE link."CourseArticleId" = assignment."CourseArticleId"
      AND link."AssessmentId" = assignment."AssessmentId"
);

CREATE TABLE IF NOT EXISTS "ArticleMaterials" (
                                                  "Id" serial PRIMARY KEY,
                                                  "CourseArticleId" integer NOT NULL REFERENCES "CourseArticles" ("Id") ON DELETE CASCADE,
    "FileName" varchar(255) NOT NULL,
    "StoredPath" varchar(512) NOT NULL,
    "ContentType" varchar(255),
    "SizeBytes" bigint NOT NULL DEFAULT 0,
    "UploadedAtUtc" timestamptz NOT NULL DEFAULT now()
    );

CREATE INDEX IF NOT EXISTS "IX_ArticleMaterials_ArticleId"
    ON "ArticleMaterials" ("CourseArticleId");

ALTER TABLE "ArticleAssignments"
    ALTER COLUMN "SnapshotCourseVersionId" DROP NOT NULL;

ALTER TABLE "AssessmentAssignments"
    ADD COLUMN IF NOT EXISTS "MentoringAssignmentId" integer REFERENCES "MentoringAssignments" ("Id") ON DELETE CASCADE;

CREATE INDEX IF NOT EXISTS "IX_AssessmentQuestions_CourseArticleId"
    ON "AssessmentQuestions" ("CourseArticleId");

CREATE INDEX IF NOT EXISTS "IX_AssessmentQuestions_TopicId"
    ON "AssessmentQuestions" ("TopicId");

CREATE UNIQUE INDEX IF NOT EXISTS "IX_AssessmentQuestions_Topic_Ordinal"
    ON "AssessmentQuestions" ("TopicId", "Ordinal")
    WHERE "TopicId" IS NOT NULL AND "AssessmentId" IS NULL;

CREATE INDEX IF NOT EXISTS "IX_AssessmentQuestionSelectionRules_AssessmentId"
    ON "AssessmentQuestionSelectionRules" ("AssessmentId");

CREATE INDEX IF NOT EXISTS "IX_AssessmentQuestionSelectionRules_TopicId"
    ON "AssessmentQuestionSelectionRules" ("TopicId");

CREATE INDEX IF NOT EXISTS "IX_AssessmentAssignments_MentoringAssignmentId"
    ON "AssessmentAssignments" ("MentoringAssignmentId");

ALTER TABLE "MentoringAssignments"
    ADD COLUMN IF NOT EXISTS "Level" integer;

CREATE INDEX IF NOT EXISTS "IX_MentoringAssignments_Level"
    ON "MentoringAssignments" ("Level");

DROP INDEX IF EXISTS "IX_AssessmentQuestionSelectionRules_Assessment_Article";

CREATE UNIQUE INDEX IF NOT EXISTS "IX_AssessmentQuestionSelectionRules_Assessment_Article"
    ON "AssessmentQuestionSelectionRules" ("AssessmentId", "CourseArticleId")
    WHERE "TopicId" IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS "IX_AssessmentQuestionSelectionRules_Assessment_Topic"
    ON "AssessmentQuestionSelectionRules" ("AssessmentId", "TopicId")
    WHERE "TopicId" IS NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS "IX_AssessmentAttempts_Assignment_Person_Ordinal"
    ON "AssessmentAttempts" ("AssessmentAssignmentId", "PersonId", "Ordinal");

CREATE UNIQUE INDEX IF NOT EXISTS "IX_AssessmentAttempts_One_InProgress"
    ON "AssessmentAttempts" ("AssessmentAssignmentId", "PersonId")
    WHERE "Status" = 1;

CREATE UNIQUE INDEX IF NOT EXISTS "IX_QuestionResponses_Attempt_Question"
    ON "QuestionResponses" ("AssessmentAttemptId", "AssessmentQuestionId");

ALTER TABLE "Assessments"
    ADD COLUMN IF NOT EXISTS "AuthorPersonId" integer REFERENCES "People" ("Id") ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS "IX_Assessments_AuthorPersonId"
    ON "Assessments" ("AuthorPersonId");

CREATE TABLE IF NOT EXISTS "AiJobs" (
    "Id" bigserial PRIMARY KEY,
    "Type" varchar(40) NOT NULL,
    "Status" integer NOT NULL DEFAULT 1,
    "OwnerPersonId" integer REFERENCES "People" ("Id") ON DELETE SET NULL,
    "TargetId" bigint,
    "InputJson" text,
    "ResultJson" text,
    "ProgressText" varchar(300),
    "Error" varchar(2000),
    "Attempts" integer NOT NULL DEFAULT 0,
    "InputTokens" bigint NOT NULL DEFAULT 0,
    "OutputTokens" bigint NOT NULL DEFAULT 0,
    "OcrPages" integer NOT NULL DEFAULT 0,
    "ImagesGenerated" integer NOT NULL DEFAULT 0,
    "CreatedAtUtc" timestamptz NOT NULL DEFAULT now(),
    "AvailableAtUtc" timestamptz NOT NULL DEFAULT now(),
    "StartedAtUtc" timestamptz,
    "FinishedAtUtc" timestamptz
    );

CREATE INDEX IF NOT EXISTS "IX_AiJobs_Status_AvailableAt"
    ON "AiJobs" ("Status", "AvailableAtUtc");

CREATE INDEX IF NOT EXISTS "IX_AiJobs_CreatedAt"
    ON "AiJobs" ("CreatedAtUtc");

CREATE INDEX IF NOT EXISTS "IX_AiJobs_Type_Target"
    ON "AiJobs" ("Type", "TargetId");

ALTER TABLE "CourseArticles"
    ADD COLUMN IF NOT EXISTS "Body" text;

ALTER TABLE "Assessments"
    ADD COLUMN IF NOT EXISTS "ShowAiFeedback" boolean NOT NULL DEFAULT true;

ALTER TABLE "AssessmentQuestions"
    ADD COLUMN IF NOT EXISTS "GradingCriteria" varchar(4000);

ALTER TABLE "QuestionResponses"
    ADD COLUMN IF NOT EXISTS "ReviewStatus" integer,
    ADD COLUMN IF NOT EXISTS "GradedBy" integer,
    ADD COLUMN IF NOT EXISTS "AiScore" numeric(5, 4),
    ADD COLUMN IF NOT EXISTS "AiConfidence" numeric(5, 4),
    ADD COLUMN IF NOT EXISTS "AiFeedback" varchar(2000),
    ADD COLUMN IF NOT EXISTS "AiDetailsJson" text,
    ADD COLUMN IF NOT EXISTS "MentorComment" varchar(2000),
    ADD COLUMN IF NOT EXISTS "GradedByPersonId" integer REFERENCES "People" ("Id") ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS "GradedAtUtc" timestamptz;

CREATE INDEX IF NOT EXISTS "IX_QuestionResponses_ReviewStatus"
    ON "QuestionResponses" ("ReviewStatus")
    WHERE "ReviewStatus" IN (1, 2, 3);
ALTER TABLE "AiJobs"
    ADD COLUMN IF NOT EXISTS "Engine" varchar(20);

CREATE TABLE IF NOT EXISTS "AiEngineSettings" (
    "Feature" varchar(40) PRIMARY KEY,
    "Engine" varchar(20) NOT NULL,
    "UpdatedAtUtc" timestamptz NOT NULL DEFAULT now(),
    "UpdatedByPersonId" integer REFERENCES "People" ("Id") ON DELETE SET NULL
    );
