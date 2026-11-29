package org.santayn.skillcheck.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAccessRegressionTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void employeeCannotAccessQuestionBank() throws Exception {
        assertEmployeeForbidden(HttpMethod.GET, "/api/v1/questions");
        assertEmployeeForbidden(HttpMethod.POST, "/api/v1/questions");
    }

    @Test
    void employeeCannotAccessRawAttemptsOrCompleteThem() throws Exception {
        assertEmployeeForbidden(HttpMethod.GET, "/api/v1/assessments/attempts");
        assertEmployeeForbidden(HttpMethod.GET, "/api/v1/assessments/attempts/1/responses");
        assertEmployeeForbidden(HttpMethod.POST, "/api/v1/assessments/attempts/1/complete");
    }

    @Test
    void employeeCannotUseTopicCrud() throws Exception {
        assertEmployeeForbidden(HttpMethod.GET, "/api/v1/topics");
        assertEmployeeForbidden(HttpMethod.POST, "/api/v1/topics");
        assertEmployeeForbidden(HttpMethod.PUT, "/api/v1/topics/1");
        assertEmployeeForbidden(HttpMethod.DELETE, "/api/v1/topics/1");
    }

    @Test
    void employeeCannotUseAdministrativeAssessmentApi() throws Exception {
        assertEmployeeForbidden(HttpMethod.GET, "/api/v1/assessments");
        assertEmployeeForbidden(HttpMethod.POST, "/api/v1/assessments");
        assertEmployeeForbidden(HttpMethod.PUT, "/api/v1/assessments/1");
        assertEmployeeForbidden(HttpMethod.DELETE, "/api/v1/assessments/1");
    }

    @Test
    void employeeCannotUseAiOrReviewQueue() throws Exception {
        assertEmployeeForbidden(HttpMethod.GET, "/api/v1/ai/status");
        assertEmployeeForbidden(HttpMethod.POST, "/api/v1/ai/questions/criteria-suggestion");
        assertEmployeeForbidden(HttpMethod.POST, "/api/v1/ai/articles/1/presentation-outline");
        assertEmployeeForbidden(HttpMethod.GET, "/api/v1/ai/images/preview");
        assertEmployeeForbidden(HttpMethod.GET, "/api/v1/results/mentor/review");
        assertEmployeeForbidden(HttpMethod.PUT, "/api/v1/results/mentor/responses/1/grade");
    }

    @Test
    void aiEngineSettingsAreAvailableOnlyToAdmins() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/v1/admin/ai-settings").with(user("mentor").roles("MENTOR")))
                .andExpect(status().isForbidden());
        assertEmployeeForbidden(HttpMethod.GET, "/api/v1/admin/ai-settings");
        mockMvc.perform(request(HttpMethod.PUT, "/api/v1/admin/ai-settings/grading")
                        .with(user("mentor").roles("MENTOR"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"engine\":\"api\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(request(HttpMethod.GET, "/api/v1/admin/ai-settings").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].feature").value("grading"));
        mockMvc.perform(request(HttpMethod.GET, "/api/v1/admin/ai-settings")
                        .with(user("operator").authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority("ai.settings.manage"))))
                .andExpect(status().isOk());
    }

    @Test
    void aiUsageIsVisibleOnlyToAdminsAndAuditors() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/v1/admin/ai-usage").with(user("mentor").roles("MENTOR")))
                .andExpect(status().isForbidden());
        assertEmployeeForbidden(HttpMethod.GET, "/api/v1/admin/ai-usage");
        mockMvc.perform(request(HttpMethod.GET, "/api/v1/admin/ai-usage").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total.jobs").exists());
        mockMvc.perform(request(HttpMethod.GET, "/api/v1/admin/ai-usage")
                        .with(user("auditor").authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority("ai.usage.read"))))
                .andExpect(status().isOk());
    }

    @Test
    void employeeCannotCreateDatabaseBackup() throws Exception {
        assertEmployeeForbidden(HttpMethod.POST, "/api/v1/admin/database-backups");
    }

    @Test
    void employeeCannotRestoreDatabaseBackup() throws Exception {
        assertEmployeeForbidden(HttpMethod.POST, "/api/v1/admin/database-backups/restore");
    }

    @Test
    void adminCanCreateDatabaseBackup() throws Exception {
        MvcResult result = mockMvc.perform(request(HttpMethod.POST, "/api/v1/admin/database-backups")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(result))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.CONTENT_DISPOSITION,
                        containsString("skill-check-database-backup-")
                ))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("application/sql")))
                .andExpect(content().string(containsString("CREATE")));
    }

    @Test
    void adminCanRestoreDatabaseBackup() throws Exception {
        MvcResult backupResult = mockMvc.perform(request(HttpMethod.POST, "/api/v1/admin/database-backups")
                        .with(user("admin").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.request().asyncStarted())
                .andReturn();
        MvcResult completedBackup = mockMvc.perform(asyncDispatch(backupResult))
                .andExpect(status().isOk())
                .andReturn();

        MockMultipartFile backupFile = new MockMultipartFile(
                "file",
                "backup.sql",
                "application/sql",
                completedBackup.getResponse().getContentAsByteArray()
        );

        mockMvc.perform(multipart("/api/v1/admin/database-backups/restore")
                        .file(backupFile)
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("restored"))
                .andExpect(jsonPath("$.fileName").value("backup.sql"));
    }

    @Test
    void readinessIsPublicAndChecksDatabase() throws Exception {
        mockMvc.perform(request(HttpMethod.GET, "/api/v1/status/readiness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ready"))
                .andExpect(jsonPath("$.database").value("up"));
    }

    private void assertEmployeeForbidden(HttpMethod method, String path) throws Exception {
        mockMvc.perform(request(method, path)
                        .with(user("employee").roles("EMPLOYEE"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }
}
