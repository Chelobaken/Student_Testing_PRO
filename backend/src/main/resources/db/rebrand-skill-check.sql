-- Переход базы Student Testing на имена Skill Check PRO (ребрендинг под корпоративное обучение).
--
-- Выполняется при старте backend до Hibernate (см. LegacySchemaMigration) и ничего не делает,
-- если база уже новая или пустая: каждое переименование проверяет, что старый объект есть,
-- а нового ещё нет. Данные не удаляются и не копируются — только переименовываются объекты
-- и заменяются коды ролей/прав, которые хранятся строками.

CREATE OR REPLACE FUNCTION pg_temp.rename_table(old_name text, new_name text) RETURNS void AS $fn$
BEGIN
    IF to_regclass(format('public.%I', old_name)) IS NOT NULL
            AND to_regclass(format('public.%I', new_name)) IS NULL THEN
        EXECUTE format('ALTER TABLE public.%I RENAME TO %I', old_name, new_name);
    END IF;
END
$fn$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION pg_temp.rename_column(table_name text, old_name text, new_name text) RETURNS void AS $fn$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns c
               WHERE c.table_schema = 'public' AND c.table_name = rename_column.table_name AND c.column_name = old_name)
            AND NOT EXISTS (SELECT 1 FROM information_schema.columns c
               WHERE c.table_schema = 'public' AND c.table_name = rename_column.table_name AND c.column_name = new_name) THEN
        EXECUTE format('ALTER TABLE public.%I RENAME COLUMN %I TO %I', table_name, old_name, new_name);
    END IF;
END
$fn$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION pg_temp.rename_constraint(table_name text, old_name text, new_name text) RETURNS void AS $fn$
DECLARE
    rel regclass := to_regclass(format('public.%I', table_name));
BEGIN
    IF rel IS NOT NULL
            AND EXISTS (SELECT 1 FROM pg_constraint WHERE conrelid = rel AND conname = old_name)
            AND NOT EXISTS (SELECT 1 FROM pg_constraint WHERE connamespace = 'public'::regnamespace AND conname = new_name)
            AND to_regclass(format('public.%I', new_name)) IS NULL THEN
        EXECUTE format('ALTER TABLE public.%I RENAME CONSTRAINT %I TO %I', table_name, old_name, new_name);
    END IF;
END
$fn$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION pg_temp.rename_index(old_name text, new_name text) RETURNS void AS $fn$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
               WHERE n.nspname = 'public' AND c.relname = old_name AND c.relkind IN ('i', 'I'))
            AND to_regclass(format('public.%I', new_name)) IS NULL THEN
        EXECUTE format('ALTER INDEX public.%I RENAME TO %I', old_name, new_name);
    END IF;
END
$fn$ LANGUAGE plpgsql;

CREATE OR REPLACE FUNCTION pg_temp.rename_sequence(old_name text, new_name text) RETURNS void AS $fn$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace
               WHERE n.nspname = 'public' AND c.relname = old_name AND c.relkind = 'S')
            AND to_regclass(format('public.%I', new_name)) IS NULL THEN
        EXECUTE format('ALTER SEQUENCE public.%I RENAME TO %I', old_name, new_name);
    END IF;
END
$fn$ LANGUAGE plpgsql;

DO $migration$
BEGIN
    -- Схема: таблицы, колонки, ограничения, индексы, последовательности.
    PERFORM pg_temp.rename_table('CourseLectures', 'CourseArticles');
    PERFORM pg_temp.rename_table('Faculties', 'Departments');
    PERFORM pg_temp.rename_table('FacultyMemberships', 'DepartmentMemberships');
    PERFORM pg_temp.rename_table('FacultySubjects', 'DepartmentSkills');
    PERFORM pg_temp.rename_table('GroupMemberships', 'TeamMemberships');
    PERFORM pg_temp.rename_table('Groups', 'Teams');
    PERFORM pg_temp.rename_table('LectureAssignments', 'ArticleAssignments');
    PERFORM pg_temp.rename_table('LectureMaterials', 'ArticleMaterials');
    PERFORM pg_temp.rename_table('LectureTestLinks', 'ArticleAssessmentLinks');
    PERFORM pg_temp.rename_table('LectureTopics', 'ArticleTopics');
    PERFORM pg_temp.rename_table('StudentLectureProgress', 'EmployeeArticleProgress');
    PERFORM pg_temp.rename_table('SubjectMembershipLoadTypes', 'SkillMembershipLoadTypes');
    PERFORM pg_temp.rename_table('SubjectMemberships', 'SkillMemberships');
    PERFORM pg_temp.rename_table('Subjects', 'Skills');
    PERFORM pg_temp.rename_table('TeachingAssignmentEnrollments', 'MentoringAssignmentEnrollments');
    PERFORM pg_temp.rename_table('TeachingAssignments', 'MentoringAssignments');
    PERFORM pg_temp.rename_table('TeachingLoadTypes', 'MentoringLoadTypes');
    PERFORM pg_temp.rename_table('TestAssignments', 'AssessmentAssignments');
    PERFORM pg_temp.rename_table('TestAttempts', 'AssessmentAttempts');
    PERFORM pg_temp.rename_table('TestQuestionSelectionRules', 'AssessmentQuestionSelectionRules');
    PERFORM pg_temp.rename_table('TestQuestions', 'AssessmentQuestions');
    PERFORM pg_temp.rename_table('Tests', 'Assessments');
    PERFORM pg_temp.rename_column('ArticleAssignments', 'SnapshotGroupId', 'SnapshotTeamId');
    PERFORM pg_temp.rename_column('ArticleAssignments', 'SnapshotSemester', 'SnapshotPeriod');
    PERFORM pg_temp.rename_column('DepartmentSkills', 'SubjectId', 'SkillId');
    PERFORM pg_temp.rename_column('CourseArticles', 'LinkedTestId', 'LinkedAssessmentId');
    PERFORM pg_temp.rename_column('TeamMemberships', 'GroupId', 'TeamId');
    PERFORM pg_temp.rename_column('SkillMembershipLoadTypes', 'SubjectMembershipId', 'SkillMembershipId');
    PERFORM pg_temp.rename_column('MentoringAssignments', 'SubjectMembershipId', 'SkillMembershipId');
    PERFORM pg_temp.rename_column('ArticleTopics', 'SubjectMembershipId', 'SkillMembershipId');
    PERFORM pg_temp.rename_column('MentoringAssignments', 'StudyCourse', 'Level');
    PERFORM pg_temp.rename_column('MentoringAssignments', 'AcademicYear', 'PlanYear');
    PERFORM pg_temp.rename_column('QuestionResponses', 'TestQuestionId', 'AssessmentQuestionId');
    PERFORM pg_temp.rename_column('ArticleMaterials', 'CourseLectureId', 'CourseArticleId');
    PERFORM pg_temp.rename_column('Teams', 'FacultyId', 'DepartmentId');
    PERFORM pg_temp.rename_column('CourseArticles', 'SubjectId', 'SkillId');
    PERFORM pg_temp.rename_column('SkillMembershipLoadTypes', 'TeachingLoadTypeId', 'MentoringLoadTypeId');
    PERFORM pg_temp.rename_column('AssessmentQuestionSelectionRules', 'CourseLectureId', 'CourseArticleId');
    PERFORM pg_temp.rename_column('ArticleAssignments', 'TeachingAssignmentId', 'MentoringAssignmentId');
    PERFORM pg_temp.rename_column('EmployeeArticleProgress', 'TeachingAssignmentEnrollmentId', 'MentoringAssignmentEnrollmentId');
    PERFORM pg_temp.rename_column('QuestionResponses', 'TeacherComment', 'MentorComment');
    PERFORM pg_temp.rename_column('ArticleTopics', 'SubjectId', 'SkillId');
    PERFORM pg_temp.rename_column('ArticleAssignments', 'SnapshotTeacherPersonId', 'SnapshotMentorPersonId');
    PERFORM pg_temp.rename_column('ArticleAssessmentLinks', 'TestId', 'AssessmentId');
    PERFORM pg_temp.rename_column('MentoringAssignments', 'Semester', 'Period');
    PERFORM pg_temp.rename_column('AssessmentAssignments', 'TeachingAssignmentId', 'MentoringAssignmentId');
    PERFORM pg_temp.rename_column('MentoringAssignmentEnrollments', 'TeachingAssignmentId', 'MentoringAssignmentId');
    PERFORM pg_temp.rename_column('CourseArticles', 'SubjectMembershipId', 'SkillMembershipId');
    PERFORM pg_temp.rename_column('MentoringAssignmentEnrollments', 'GroupId', 'TeamId');
    PERFORM pg_temp.rename_column('CourseTemplates', 'SubjectId', 'SkillId');
    PERFORM pg_temp.rename_column('EmployeeArticleProgress', 'LectureAssignmentId', 'ArticleAssignmentId');
    PERFORM pg_temp.rename_column('ArticleAssessmentLinks', 'CourseLectureId', 'CourseArticleId');
    PERFORM pg_temp.rename_column('SkillMemberships', 'SubjectId', 'SkillId');
    PERFORM pg_temp.rename_column('AssessmentAttempts', 'TestAssignmentId', 'AssessmentAssignmentId');
    PERFORM pg_temp.rename_column('AssessmentQuestions', 'TestId', 'AssessmentId');
    PERFORM pg_temp.rename_column('MentoringAssignmentEnrollments', 'GroupMembershipId', 'TeamMembershipId');
    PERFORM pg_temp.rename_column('AssessmentAttempts', 'TeachingAssignmentEnrollmentId', 'MentoringAssignmentEnrollmentId');
    PERFORM pg_temp.rename_column('MentoringAssignments', 'GroupId', 'TeamId');
    PERFORM pg_temp.rename_column('QuestionResponses', 'TestAttemptId', 'AssessmentAttemptId');
    PERFORM pg_temp.rename_column('DepartmentSkills', 'FacultyId', 'DepartmentId');
    PERFORM pg_temp.rename_column('AssessmentAssignments', 'CourseLectureId', 'CourseArticleId');
    PERFORM pg_temp.rename_column('ArticleAssignments', 'SnapshotAcademicYear', 'SnapshotPlanYear');
    PERFORM pg_temp.rename_column('AssessmentQuestions', 'CourseLectureId', 'CourseArticleId');
    PERFORM pg_temp.rename_column('DepartmentMemberships', 'FacultyId', 'DepartmentId');
    PERFORM pg_temp.rename_column('AssessmentQuestionSelectionRules', 'TestId', 'AssessmentId');
    PERFORM pg_temp.rename_column('ArticleAssignments', 'CourseLectureId', 'CourseArticleId');
    PERFORM pg_temp.rename_column('QuestionOptions', 'TestQuestionId', 'AssessmentQuestionId');
    PERFORM pg_temp.rename_column('AssessmentAssignments', 'TestId', 'AssessmentId');
    PERFORM pg_temp.rename_column('ArticleTopics', 'CourseLectureId', 'CourseArticleId');
    PERFORM pg_temp.rename_constraint('CourseArticles', 'CourseLectures_pkey', 'CourseArticles_pkey');
    PERFORM pg_temp.rename_constraint('Departments', 'Faculties_pkey', 'Departments_pkey');
    PERFORM pg_temp.rename_constraint('DepartmentMemberships', 'FacultyMemberships_pkey', 'DepartmentMemberships_pkey');
    PERFORM pg_temp.rename_constraint('DepartmentSkills', 'FacultySubjects_pkey', 'DepartmentSkills_pkey');
    PERFORM pg_temp.rename_constraint('TeamMemberships', 'GroupMemberships_pkey', 'TeamMemberships_pkey');
    PERFORM pg_temp.rename_constraint('Teams', 'Groups_pkey', 'Teams_pkey');
    PERFORM pg_temp.rename_constraint('ArticleAssignments', 'LectureAssignments_pkey', 'ArticleAssignments_pkey');
    PERFORM pg_temp.rename_constraint('ArticleMaterials', 'LectureMaterials_pkey', 'ArticleMaterials_pkey');
    PERFORM pg_temp.rename_constraint('ArticleAssessmentLinks', 'LectureTestLinks_pkey', 'ArticleAssessmentLinks_pkey');
    PERFORM pg_temp.rename_constraint('ArticleTopics', 'LectureTopics_pkey', 'ArticleTopics_pkey');
    PERFORM pg_temp.rename_constraint('EmployeeArticleProgress', 'StudentLectureProgress_pkey', 'EmployeeArticleProgress_pkey');
    PERFORM pg_temp.rename_constraint('SkillMembershipLoadTypes', 'SubjectMembershipLoadTypes_pkey', 'SkillMembershipLoadTypes_pkey');
    PERFORM pg_temp.rename_constraint('SkillMemberships', 'SubjectMemberships_pkey', 'SkillMemberships_pkey');
    PERFORM pg_temp.rename_constraint('Skills', 'Subjects_pkey', 'Skills_pkey');
    PERFORM pg_temp.rename_constraint('MentoringAssignmentEnrollments', 'TeachingAssignmentEnrollments_pkey', 'MentoringAssignmentEnrollments_pkey');
    PERFORM pg_temp.rename_constraint('MentoringAssignments', 'TeachingAssignments_pkey', 'MentoringAssignments_pkey');
    PERFORM pg_temp.rename_constraint('MentoringLoadTypes', 'TeachingLoadTypes_pkey', 'MentoringLoadTypes_pkey');
    PERFORM pg_temp.rename_constraint('AssessmentAssignments', 'TestAssignments_pkey', 'AssessmentAssignments_pkey');
    PERFORM pg_temp.rename_constraint('AssessmentAttempts', 'TestAttempts_pkey', 'AssessmentAttempts_pkey');
    PERFORM pg_temp.rename_constraint('AssessmentQuestionSelectionRules', 'TestQuestionSelectionRules_pkey', 'AssessmentQuestionSelectionRules_pkey');
    PERFORM pg_temp.rename_constraint('AssessmentQuestions', 'TestQuestions_pkey', 'AssessmentQuestions_pkey');
    PERFORM pg_temp.rename_constraint('Assessments', 'Tests_pkey', 'Assessments_pkey');
    PERFORM pg_temp.rename_constraint('ArticleTopics', 'FK_LectureTopics_Subjects', 'FK_ArticleTopics_Skills');
    PERFORM pg_temp.rename_constraint('ArticleTopics', 'FK_LectureTopics_SubjectMemberships', 'FK_ArticleTopics_SkillMemberships');
    PERFORM pg_temp.rename_constraint('AssessmentQuestionSelectionRules', 'CK_TestQuestionSelectionRules_TypeCounts', 'CK_AssessmentQuestionSelectionRules_TypeCounts');
    PERFORM pg_temp.rename_constraint('CourseArticles', 'FK_CourseLectures_Subjects', 'FK_CourseArticles_Skills');
    PERFORM pg_temp.rename_constraint('CourseArticles', 'FK_CourseLectures_SubjectMemberships', 'FK_CourseArticles_SkillMemberships');
    PERFORM pg_temp.rename_index('CourseLectures_pkey', 'CourseArticles_pkey');
    PERFORM pg_temp.rename_index('Faculties_pkey', 'Departments_pkey');
    PERFORM pg_temp.rename_index('FacultyMemberships_pkey', 'DepartmentMemberships_pkey');
    PERFORM pg_temp.rename_index('FacultySubjects_pkey', 'DepartmentSkills_pkey');
    PERFORM pg_temp.rename_index('GroupMemberships_pkey', 'TeamMemberships_pkey');
    PERFORM pg_temp.rename_index('Groups_pkey', 'Teams_pkey');
    PERFORM pg_temp.rename_index('LectureAssignments_pkey', 'ArticleAssignments_pkey');
    PERFORM pg_temp.rename_index('LectureMaterials_pkey', 'ArticleMaterials_pkey');
    PERFORM pg_temp.rename_index('LectureTestLinks_pkey', 'ArticleAssessmentLinks_pkey');
    PERFORM pg_temp.rename_index('LectureTopics_pkey', 'ArticleTopics_pkey');
    PERFORM pg_temp.rename_index('StudentLectureProgress_pkey', 'EmployeeArticleProgress_pkey');
    PERFORM pg_temp.rename_index('SubjectMembershipLoadTypes_pkey', 'SkillMembershipLoadTypes_pkey');
    PERFORM pg_temp.rename_index('SubjectMemberships_pkey', 'SkillMemberships_pkey');
    PERFORM pg_temp.rename_index('Subjects_pkey', 'Skills_pkey');
    PERFORM pg_temp.rename_index('TeachingAssignmentEnrollments_pkey', 'MentoringAssignmentEnrollments_pkey');
    PERFORM pg_temp.rename_index('TeachingAssignments_pkey', 'MentoringAssignments_pkey');
    PERFORM pg_temp.rename_index('TeachingLoadTypes_pkey', 'MentoringLoadTypes_pkey');
    PERFORM pg_temp.rename_index('TestAssignments_pkey', 'AssessmentAssignments_pkey');
    PERFORM pg_temp.rename_index('TestAttempts_pkey', 'AssessmentAttempts_pkey');
    PERFORM pg_temp.rename_index('TestQuestionSelectionRules_pkey', 'AssessmentQuestionSelectionRules_pkey');
    PERFORM pg_temp.rename_index('TestQuestions_pkey', 'AssessmentQuestions_pkey');
    PERFORM pg_temp.rename_index('Tests_pkey', 'Assessments_pkey');
    PERFORM pg_temp.rename_index('IX_FacultySubjects_Faculty_Subject', 'IX_DepartmentSkills_Department_Skill');
    PERFORM pg_temp.rename_index('IX_LectureTopics_CourseLectureId', 'IX_ArticleTopics_CourseArticleId');
    PERFORM pg_temp.rename_index('IX_LectureTopics_SubjectId', 'IX_ArticleTopics_SkillId');
    PERFORM pg_temp.rename_index('IX_LectureTopics_SubjectMembershipId', 'IX_ArticleTopics_SkillMembershipId');
    PERFORM pg_temp.rename_index('IX_LectureTopics_SubjectMembership_Ordinal', 'IX_ArticleTopics_SkillMembership_Ordinal');
    PERFORM pg_temp.rename_index('IX_CourseLectures_SubjectId', 'IX_CourseArticles_SkillId');
    PERFORM pg_temp.rename_index('IX_CourseLectures_SubjectMembershipId', 'IX_CourseArticles_SkillMembershipId');
    PERFORM pg_temp.rename_index('IX_CourseLectures_SubjectMembership_Ordinal', 'IX_CourseArticles_SkillMembership_Ordinal');
    PERFORM pg_temp.rename_index('IX_CourseLectures_CourseVersion_Ordinal', 'IX_CourseArticles_CourseVersion_Ordinal');
    PERFORM pg_temp.rename_index('IX_LectureTestLinks_Lecture_Test', 'IX_ArticleAssessmentLinks_Article_Assessment');
    PERFORM pg_temp.rename_index('IX_LectureTestLinks_TestId', 'IX_ArticleAssessmentLinks_AssessmentId');
    PERFORM pg_temp.rename_index('IX_LectureMaterials_LectureId', 'IX_ArticleMaterials_ArticleId');
    PERFORM pg_temp.rename_index('IX_TestQuestions_CourseLectureId', 'IX_AssessmentQuestions_CourseArticleId');
    PERFORM pg_temp.rename_index('IX_TestQuestions_TopicId', 'IX_AssessmentQuestions_TopicId');
    PERFORM pg_temp.rename_index('IX_TestQuestions_Topic_Ordinal', 'IX_AssessmentQuestions_Topic_Ordinal');
    PERFORM pg_temp.rename_index('IX_TestQuestionSelectionRules_TestId', 'IX_AssessmentQuestionSelectionRules_AssessmentId');
    PERFORM pg_temp.rename_index('IX_TestQuestionSelectionRules_TopicId', 'IX_AssessmentQuestionSelectionRules_TopicId');
    PERFORM pg_temp.rename_index('IX_TestAssignments_TeachingAssignmentId', 'IX_AssessmentAssignments_MentoringAssignmentId');
    PERFORM pg_temp.rename_index('IX_TeachingAssignments_StudyCourse', 'IX_MentoringAssignments_Level');
    PERFORM pg_temp.rename_index('IX_TestQuestionSelectionRules_Test_Topic', 'IX_AssessmentQuestionSelectionRules_Assessment_Topic');
    PERFORM pg_temp.rename_index('IX_TestAttempts_Assignment_Person_Ordinal', 'IX_AssessmentAttempts_Assignment_Person_Ordinal');
    PERFORM pg_temp.rename_index('IX_TestAttempts_One_InProgress', 'IX_AssessmentAttempts_One_InProgress');
    PERFORM pg_temp.rename_index('IX_Tests_AuthorPersonId', 'IX_Assessments_AuthorPersonId');
    PERFORM pg_temp.rename_index('IX_LectureTopics_Lecture_Ordinal', 'IX_ArticleTopics_Article_Ordinal');
    PERFORM pg_temp.rename_index('IX_TestQuestionSelectionRules_Test_Lecture', 'IX_AssessmentQuestionSelectionRules_Assessment_Article');
    PERFORM pg_temp.rename_sequence('CourseLectures_Id_seq', 'CourseArticles_Id_seq');
    PERFORM pg_temp.rename_sequence('Faculties_Id_seq', 'Departments_Id_seq');
    PERFORM pg_temp.rename_sequence('FacultyMemberships_Id_seq', 'DepartmentMemberships_Id_seq');
    PERFORM pg_temp.rename_sequence('FacultySubjects_Id_seq', 'DepartmentSkills_Id_seq');
    PERFORM pg_temp.rename_sequence('GroupMemberships_Id_seq', 'TeamMemberships_Id_seq');
    PERFORM pg_temp.rename_sequence('Groups_Id_seq', 'Teams_Id_seq');
    PERFORM pg_temp.rename_sequence('LectureAssignments_Id_seq', 'ArticleAssignments_Id_seq');
    PERFORM pg_temp.rename_sequence('LectureMaterials_Id_seq', 'ArticleMaterials_Id_seq');
    PERFORM pg_temp.rename_sequence('LectureTestLinks_Id_seq', 'ArticleAssessmentLinks_Id_seq');
    PERFORM pg_temp.rename_sequence('LectureTopics_Id_seq', 'ArticleTopics_Id_seq');
    PERFORM pg_temp.rename_sequence('StudentLectureProgress_Id_seq', 'EmployeeArticleProgress_Id_seq');
    PERFORM pg_temp.rename_sequence('SubjectMembershipLoadTypes_Id_seq', 'SkillMembershipLoadTypes_Id_seq');
    PERFORM pg_temp.rename_sequence('SubjectMemberships_Id_seq', 'SkillMemberships_Id_seq');
    PERFORM pg_temp.rename_sequence('Subjects_Id_seq', 'Skills_Id_seq');
    PERFORM pg_temp.rename_sequence('TeachingAssignmentEnrollments_Id_seq', 'MentoringAssignmentEnrollments_Id_seq');
    PERFORM pg_temp.rename_sequence('TeachingAssignments_Id_seq', 'MentoringAssignments_Id_seq');
    PERFORM pg_temp.rename_sequence('TeachingLoadTypes_Id_seq', 'MentoringLoadTypes_Id_seq');
    PERFORM pg_temp.rename_sequence('TestAssignments_Id_seq', 'AssessmentAssignments_Id_seq');
    PERFORM pg_temp.rename_sequence('TestAttempts_Id_seq', 'AssessmentAttempts_Id_seq');
    PERFORM pg_temp.rename_sequence('TestQuestionSelectionRules_Id_seq', 'AssessmentQuestionSelectionRules_Id_seq');
    PERFORM pg_temp.rename_sequence('TestQuestions_Id_seq', 'AssessmentQuestions_Id_seq');
    PERFORM pg_temp.rename_sequence('Tests_Id_seq', 'Assessments_Id_seq');

    -- Данные, которые хранятся строками: роли, права, типы нагрузки, функции ИИ.
    IF to_regclass('public."Roles"') IS NOT NULL THEN
        UPDATE "Roles" SET "Name" = 'EMPLOYEE', "Description" = 'Employee'
        WHERE "Name" = 'STUDENT' AND NOT EXISTS (SELECT 1 FROM "Roles" WHERE "Name" = 'EMPLOYEE');
        UPDATE "Roles" SET "Name" = 'MENTOR', "Description" = 'Mentor'
        WHERE "Name" = 'TEACHER' AND NOT EXISTS (SELECT 1 FROM "Roles" WHERE "Name" = 'MENTOR');
    END IF;

    IF to_regclass('public."Permissions"') IS NOT NULL THEN
        UPDATE "Permissions" p SET "Name" = m.new_name, "Description" = m.description
        FROM (VALUES
            ('academic.manage', 'org.manage', 'Manage departments, teams, skills and memberships'),
            ('teaching.manage', 'mentoring.manage', 'Manage mentoring assignments and enrollments'),
            ('tests.manage', 'assessments.manage', 'Manage assessments and assignments'),
            ('tests.take', 'assessments.take', 'Take assigned assessments'),
            ('lectures.read', 'articles.read', 'Read assigned articles')
        ) AS m(old_name, new_name, description)
        WHERE p."Name" = m.old_name
          AND NOT EXISTS (SELECT 1 FROM "Permissions" x WHERE x."Name" = m.new_name);
        UPDATE "Permissions" SET "Description" = 'Manage course templates, versions and articles'
        WHERE "Name" = 'courses.manage';
        UPDATE "Permissions" SET "Description" = 'Manage assessment questions and options'
        WHERE "Name" = 'questions.manage';
    END IF;

    IF to_regclass('public."MentoringLoadTypes"') IS NOT NULL THEN
        UPDATE "MentoringLoadTypes" SET "Name" = 'Theory', "Description" = 'Theory sessions'
        WHERE "Name" = 'Lecture' AND NOT EXISTS (SELECT 1 FROM "MentoringLoadTypes" WHERE "Name" = 'Theory');
        UPDATE "MentoringLoadTypes" SET "Name" = 'Workshop', "Description" = 'Workshop sessions'
        WHERE "Name" = 'Laboratory' AND NOT EXISTS (SELECT 1 FROM "MentoringLoadTypes" WHERE "Name" = 'Workshop');
        UPDATE "MentoringLoadTypes" SET "Description" = 'Practice sessions'
        WHERE "Name" = 'Practice' AND "Description" = 'Practice classes';
    END IF;

    IF to_regclass('public."AiEngineSettings"') IS NOT NULL THEN
        UPDATE "AiEngineSettings" SET "Feature" = 'ARTICLE_SCAN'
        WHERE "Feature" = 'LECTURE_SCAN' AND NOT EXISTS (SELECT 1 FROM "AiEngineSettings" WHERE "Feature" = 'ARTICLE_SCAN');
    END IF;
    IF to_regclass('public."AiJobs"') IS NOT NULL THEN
        UPDATE "AiJobs" SET "Type" = 'ARTICLE_SCAN' WHERE "Type" = 'LECTURE_SCAN';
    END IF;

    -- Демо-данные DataLoader находит по этим ключам: без замены он создал бы дубликаты.
    IF to_regclass('public."CourseArticles"') IS NOT NULL THEN
        UPDATE "CourseArticles" a SET "ContentFolderKey" = replace(a."ContentFolderKey", '-lecture', '-article')
        WHERE a."ContentFolderKey" IN ('seed-informatics-lecture', 'seed-databases-lecture', 'seed-algorithms-lecture')
          AND NOT EXISTS (SELECT 1 FROM "CourseArticles" x
                          WHERE x."ContentFolderKey" = replace(a."ContentFolderKey", '-lecture', '-article'));
    END IF;
    IF to_regclass('public."Assessments"') IS NOT NULL THEN
        UPDATE "Assessments" t SET "Title" = replace(t."Title", ' Test', ' Assessment')
        WHERE t."Title" IN ('Seed Informatics Test', 'Seed Databases Test', 'Seed Algorithms Test')
          AND NOT EXISTS (SELECT 1 FROM "Assessments" x WHERE x."Title" = replace(t."Title", ' Test', ' Assessment'));
    END IF;
END
$migration$;
