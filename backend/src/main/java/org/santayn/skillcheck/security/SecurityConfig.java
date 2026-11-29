package org.santayn.skillcheck.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.santayn.skillcheck.service.UserRegisterService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final String[] ADMIN_AUTHORITIES = {
            "ROLE_ADMIN", "ADMIN", "roles.manage", "ROLES.MANAGE"
    };

    private static final String[] STRICT_ADMIN_AUTHORITIES = {
            "ROLE_ADMIN", "ADMIN"
    };

    private static final String[] USER_READ_AUTHORITIES = {
            "ROLE_ADMIN", "ADMIN", "users.read", "USERS.READ"
    };

    private static final String[] USER_WRITE_AUTHORITIES = {
            "ROLE_ADMIN", "ADMIN", "users.write", "USERS.WRITE"
    };

    private static final String[] PEOPLE_READ_AUTHORITIES = {
            "ROLE_ADMIN", "ADMIN", "ROLE_MENTOR", "MENTOR",
            "people.read", "PEOPLE.READ", "users.read", "USERS.READ"
    };

    private static final String[] PEOPLE_WRITE_AUTHORITIES = {
            "ROLE_ADMIN", "ADMIN", "people.write", "PEOPLE.WRITE", "users.write", "USERS.WRITE"
    };

    private static final String[] ORG_WRITE_AUTHORITIES = {
            "ROLE_ADMIN", "ADMIN", "org.manage", "ORG.MANAGE"
    };

    private static final String[] MENTORING_WRITE_AUTHORITIES = {
            "ROLE_ADMIN", "ADMIN", "ROLE_MENTOR", "MENTOR",
            "mentoring.manage", "MENTORING.MANAGE"
    };

    private static final String[] COURSE_WRITE_AUTHORITIES = {
            "ROLE_ADMIN", "ADMIN", "ROLE_MENTOR", "MENTOR",
            "courses.manage", "COURSES.MANAGE"
    };

    private static final String[] ASSESSMENT_WRITE_AUTHORITIES = {
            "ROLE_ADMIN", "ADMIN", "ROLE_MENTOR", "MENTOR",
            "assessments.manage", "ASSESSMENTS.MANAGE"
    };

    private static final String[] QUESTION_WRITE_AUTHORITIES = {
            "ROLE_ADMIN", "ADMIN", "ROLE_MENTOR", "MENTOR",
            "questions.manage", "QUESTIONS.MANAGE"
    };

    private static final String[] AI_USAGE_AUTHORITIES = {
            "ROLE_ADMIN", "ADMIN", "ai.usage.read", "AI.USAGE.READ"
    };

    private static final String[] AI_SETTINGS_AUTHORITIES = {
            "ROLE_ADMIN", "ADMIN", "ai.settings.manage", "AI.SETTINGS.MANAGE"
    };

    private static final String[] AI_AUTHORITIES = {
            "ROLE_ADMIN", "ADMIN", "ROLE_MENTOR", "MENTOR",
            "courses.manage", "COURSES.MANAGE", "questions.manage", "QUESTIONS.MANAGE"
    };

    @Bean
    @Order(1)
    public SecurityFilterChain apiSecurityFilterChain(HttpSecurity http,
                                                      JwtAuthenticationFilter jwtAuthenticationFilter,
                                                      AuthenticationProvider authenticationProvider,
                                                      ObjectMapper objectMapper) throws Exception {
        http
                .securityMatcher("/api/v1/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(sessionManagementConfigurer ->
                        sessionManagementConfigurer.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authenticationProvider(authenticationProvider)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .exceptionHandling(exceptionHandlingConfigurer -> exceptionHandlingConfigurer
                        .authenticationEntryPoint((request, response, authException) ->
                                writeSecurityError(
                                        response,
                                        request,
                                        objectMapper,
                                        HttpServletResponse.SC_UNAUTHORIZED,
                                        "unauthorized",
                                        "Authentication is required."
                                )
                        )
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                writeSecurityError(
                                        response,
                                        request,
                                        objectMapper,
                                        HttpServletResponse.SC_FORBIDDEN,
                                        "forbidden",
                                        "Not enough permissions."
                                )
                        )
                )
                .authorizeHttpRequests(authorizationManagerRequestMatcherRegistry ->
                        authorizationManagerRequestMatcherRegistry
                                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                                .requestMatchers(
                                        "/api/v1/auth/login",
                                        "/api/v1/auth/register",
                                        "/api/v1/auth/refresh",
                                        "/api/v1/status",
                                        "/api/v1/status/**"
                                ).permitAll()
                                .requestMatchers("/api/v1/public/learning/**").authenticated()
                                .requestMatchers(
                                        HttpMethod.POST,
                                        "/api/v1/admin/database-backups",
                                        "/api/v1/admin/database-backups/restore"
                                )
                                .hasAnyAuthority(STRICT_ADMIN_AUTHORITIES)
                                .requestMatchers("/api/v1/admin/ai-usage", "/api/v1/admin/ai-usage/**")
                                .hasAnyAuthority(AI_USAGE_AUTHORITIES)
                                .requestMatchers("/api/v1/admin/ai-settings", "/api/v1/admin/ai-settings/**")
                                .hasAnyAuthority(AI_SETTINGS_AUTHORITIES)
                                .requestMatchers("/api/v1/roles/**").hasAnyAuthority(ADMIN_AUTHORITIES)
                                .requestMatchers("/api/v1/assessments/attempts/**", "/api/v1/assessments/responses/**")
                                .hasAnyAuthority(ADMIN_AUTHORITIES)
                                .requestMatchers(HttpMethod.POST, "/api/v1/assessments/assignments/*/attempts")
                                .hasAnyAuthority(ADMIN_AUTHORITIES)
                                .requestMatchers("/api/v1/questions/**").hasAnyAuthority(QUESTION_WRITE_AUTHORITIES)
                                .requestMatchers("/api/v1/topics/**").hasAnyAuthority(QUESTION_WRITE_AUTHORITIES)
                                .requestMatchers("/api/v1/assessments/**").hasAnyAuthority(ASSESSMENT_WRITE_AUTHORITIES)
                                .requestMatchers("/api/v1/courses/**").hasAnyAuthority(COURSE_WRITE_AUTHORITIES)
                                .requestMatchers("/api/v1/articles/**").hasAnyAuthority(COURSE_WRITE_AUTHORITIES)
                                .requestMatchers("/api/v1/results/mentor/**").hasAnyAuthority(ASSESSMENT_WRITE_AUTHORITIES)
                                .requestMatchers("/api/v1/ai/**").hasAnyAuthority(AI_AUTHORITIES)
                                .requestMatchers("/api/v1/results/employee/**").authenticated()
                                .requestMatchers(HttpMethod.POST, "/api/v1/memberships/**").hasAnyAuthority(ADMIN_AUTHORITIES)
                                .requestMatchers(HttpMethod.PUT, "/api/v1/memberships/**").hasAnyAuthority(ADMIN_AUTHORITIES)
                                .requestMatchers(HttpMethod.DELETE, "/api/v1/memberships/**").hasAnyAuthority(ADMIN_AUTHORITIES)
                                .requestMatchers(HttpMethod.POST, "/api/v1/departments/**", "/api/v1/teams/**", "/api/v1/skills/**")
                                .hasAnyAuthority(ORG_WRITE_AUTHORITIES)
                                .requestMatchers(HttpMethod.PUT, "/api/v1/departments/**", "/api/v1/teams/**", "/api/v1/skills/**")
                                .hasAnyAuthority(ORG_WRITE_AUTHORITIES)
                                .requestMatchers(HttpMethod.DELETE, "/api/v1/departments/**", "/api/v1/teams/**", "/api/v1/skills/**")
                                .hasAnyAuthority(ORG_WRITE_AUTHORITIES)
                                .requestMatchers(
                                        HttpMethod.POST,
                                        "/api/v1/mentoring/load-types",
                                        "/api/v1/mentoring/load-types/**"
                                ).hasAnyAuthority(ADMIN_AUTHORITIES)
                                .requestMatchers(
                                        HttpMethod.PUT,
                                        "/api/v1/mentoring/load-types",
                                        "/api/v1/mentoring/load-types/**"
                                ).hasAnyAuthority(ADMIN_AUTHORITIES)
                                .requestMatchers(HttpMethod.POST, "/api/v1/mentoring/assignments")
                                .hasAnyAuthority(ADMIN_AUTHORITIES)
                                .requestMatchers(
                                        HttpMethod.PUT,
                                        "/api/v1/mentoring/assignments/*",
                                        "/api/v1/mentoring/assignments/*/status"
                                ).hasAnyAuthority(ADMIN_AUTHORITIES)
                                .requestMatchers(HttpMethod.POST, "/api/v1/mentoring/**").hasAnyAuthority(MENTORING_WRITE_AUTHORITIES)
                                .requestMatchers(HttpMethod.PUT, "/api/v1/mentoring/**").hasAnyAuthority(MENTORING_WRITE_AUTHORITIES)
                                .requestMatchers(HttpMethod.DELETE, "/api/v1/mentoring/**").hasAnyAuthority(MENTORING_WRITE_AUTHORITIES)
                                .requestMatchers(HttpMethod.GET, "/api/v1/users/me").authenticated()
                                .requestMatchers(HttpMethod.GET, "/api/v1/users/people/**").hasAnyAuthority(PEOPLE_READ_AUTHORITIES)
                                .requestMatchers(HttpMethod.POST, "/api/v1/users/people/**").hasAnyAuthority(PEOPLE_WRITE_AUTHORITIES)
                                .requestMatchers(HttpMethod.PUT, "/api/v1/users/people/**").hasAnyAuthority(PEOPLE_WRITE_AUTHORITIES)
                                .requestMatchers(HttpMethod.PUT, "/api/v1/users/*/person").hasAnyAuthority(ADMIN_AUTHORITIES)
                                .requestMatchers(HttpMethod.PUT, "/api/v1/users/*/roles").hasAnyAuthority(ADMIN_AUTHORITIES)
                                .requestMatchers(HttpMethod.PUT, "/api/v1/users/*/permissions").hasAnyAuthority(ADMIN_AUTHORITIES)
                                .requestMatchers(HttpMethod.PUT, "/api/v1/users/*/active").hasAnyAuthority(USER_WRITE_AUTHORITIES)
                                .requestMatchers(HttpMethod.GET, "/api/v1/users/**").hasAnyAuthority(USER_READ_AUTHORITIES)
                                .anyRequest().authenticated()
                );

        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain nonApiSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher("/**")
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .authorizeHttpRequests(authorizationManagerRequestMatcherRegistry ->
                        authorizationManagerRequestMatcherRegistry
                                .requestMatchers(
                                        "/swagger-ui.html",
                                        "/swagger-ui/**",
                                        "/v3/api-docs/**",
                                        "/error"
                                ).permitAll()
                                .anyRequest().denyAll()
                );

        return http.build();
    }

    @Bean
    public AuthenticationProvider authenticationProvider(UserRegisterService userRegisterService,
                                                         PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider authenticationProvider = new DaoAuthenticationProvider();
        authenticationProvider.setUserDetailsService(userRegisterService);
        authenticationProvider.setPasswordEncoder(passwordEncoder);
        return authenticationProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins:http://localhost:[*],http://127.0.0.1:[*]}") List<String> allowedOrigins) {
        CorsConfiguration corsConfiguration = new CorsConfiguration();

        corsConfiguration.setAllowedOriginPatterns(allowedOrigins);
        corsConfiguration.setAllowedMethods(List.of(
                "GET",
                "POST",
                "PUT",
                "PATCH",
                "DELETE",
                "OPTIONS"
        ));
        corsConfiguration.setAllowedHeaders(List.of("*"));
        corsConfiguration.setExposedHeaders(List.of(
                "Authorization",
                "Content-Type",
                "Content-Disposition",
                "Content-Length"
        ));
        corsConfiguration.setAllowCredentials(false);
        corsConfiguration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource urlBasedCorsConfigurationSource = new UrlBasedCorsConfigurationSource();
        urlBasedCorsConfigurationSource.registerCorsConfiguration("/**", corsConfiguration);
        return urlBasedCorsConfigurationSource;
    }

    private void writeSecurityError(HttpServletResponse response,
                                    HttpServletRequest request,
                                    ObjectMapper objectMapper,
                                    int status,
                                    String error,
                                    String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        org.santayn.skillcheck.web.dto.common.ErrorResponse responseBody =
                org.santayn.skillcheck.web.dto.common.ErrorResponse.of(
                        error,
                        message,
                        UUID.randomUUID().toString()
                );

        objectMapper.writeValue(response.getWriter(), responseBody);
    }
}
