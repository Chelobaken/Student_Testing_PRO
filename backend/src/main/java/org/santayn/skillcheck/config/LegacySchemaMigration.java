package org.santayn.skillcheck.config;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.Statement;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.orm.jpa.EntityManagerFactoryDependsOnPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.StreamUtils;

/**
 * Переводит базу, созданную до ребрендинга (Student Testing), на имена Skill Check PRO:
 * таблицы, колонки, индексы и строковые коды ролей/прав (скрипт {@code db/rebrand-skill-check.sql}).
 *
 * <p>Должна отработать раньше Hibernate: {@code ddl-auto=validate} иначе не найдёт новые таблицы,
 * а {@code update} создаст рядом пустые. Поэтому {@code EntityManagerFactory} зависит от этого бина.
 * Скрипт идемпотентный — на новой или уже переведённой базе ничего не меняет. На не-PostgreSQL базах
 * (H2 в тестах) не выполняется.
 */
@Configuration(proxyBeanMethods = false)
public class LegacySchemaMigration {

    static final String BEAN_NAME = "legacySchemaRenamer";
    private static final String SCRIPT = "db/rebrand-skill-check.sql";

    @Bean(BEAN_NAME)
    Renamer legacySchemaRenamer(DataSource dataSource) {
        return new Renamer(dataSource);
    }

    @Bean
    static EntityManagerFactoryDependsOnPostProcessor legacySchemaRenamerDependency() {
        return new EntityManagerFactoryDependsOnPostProcessor(BEAN_NAME);
    }

    static final class Renamer implements InitializingBean {

        private static final Logger log = LoggerFactory.getLogger(Renamer.class);
        private final DataSource dataSource;

        Renamer(DataSource dataSource) {
            this.dataSource = dataSource;
        }

        @Override
        public void afterPropertiesSet() throws Exception {
            try (Connection connection = dataSource.getConnection()) {
                String product = connection.getMetaData().getDatabaseProductName();
                if (!"PostgreSQL".equalsIgnoreCase(product)) {
                    return;
                }
                String script = StreamUtils.copyToString(
                        new ClassPathResource(SCRIPT).getInputStream(), StandardCharsets.UTF_8);
                boolean autoCommit = connection.getAutoCommit();
                connection.setAutoCommit(false);
                try (Statement statement = connection.createStatement()) {
                    statement.execute(script);
                    connection.commit();
                } catch (Exception failed) {
                    connection.rollback();
                    throw failed;
                } finally {
                    connection.setAutoCommit(autoCommit);
                }
                log.info("Legacy schema check for Skill Check PRO names completed");
            }
        }
    }
}
