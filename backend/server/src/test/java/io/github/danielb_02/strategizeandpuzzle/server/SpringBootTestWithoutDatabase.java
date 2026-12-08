package io.github.danielb_02.strategizeandpuzzle.server;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

/**
 * The full application with MockMvc, but without a database, so it runs in the quick check.
 *
 * <p>The URL points at a closed port, Flyway is off and Hibernate neither reads JDBC metadata nor validates the
 * schema. Hikari only connects on first use, so the context starts; anything that queries the database at
 * startup or in a health check makes the test fail.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(
        properties = {
            "DATABASE_URL=jdbc:postgresql://127.0.0.1:1/unreachable",
            "spring.flyway.enabled=false",
            "spring.jpa.hibernate.ddl-auto=none",
            "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
            "spring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false"
        })
@AutoConfigureMockMvc
public @interface SpringBootTestWithoutDatabase {}
