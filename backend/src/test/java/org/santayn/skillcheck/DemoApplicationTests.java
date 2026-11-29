package org.santayn.skillcheck;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class DemoApplicationTests {

	@Autowired
	private RequestMappingHandlerMapping requestMappingHandlerMapping;

	@Test
	void contextLoads() {
	}

	@Test
	void exposesNewApiWithoutLegacyCompatibilityRoutes() {
		Set<String> routes = requestMappingHandlerMapping.getHandlerMethods()
				.keySet()
				.stream()
				.flatMap(mappingInfo -> mappingInfo.getPatternValues().stream())
				.collect(Collectors.toSet());

		assertThat(routes)
				.allMatch(route -> !route.equals("/api")
						&& (!route.startsWith("/api/") || route.startsWith("/api/v1/")));

		assertThat(routes)
				.contains(
						"/api/v1/status/readiness",
						"/api/v1/courses/templates",
						"/api/v1/memberships/skills",
						"/api/v1/mentoring/assignments",
						"/api/v1/public/learning/skills/{skillId}",
						"/api/v1/results/mentor/data",
						"/api/v1/public/learning/assessment-assignments/{assignmentId}/attempts/start"
				)
				.doesNotContain(
						"/api/v1/public/learning/assessments/{assessmentId}/submit",
						"/api/v1/mentor-skills/me",
						"/api/v1/team-employees/{teamId}",
						"/api/v1/department-skills/{departmentId}",
						"/api/v1/mentor/results/data",
						"/api/v1/skills/{skillId}/topics"
				);
	}
}
