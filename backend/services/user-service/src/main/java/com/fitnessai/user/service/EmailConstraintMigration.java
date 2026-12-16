package com.fitnessai.user.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;

/**
 * Emails are no longer unique: several accounts may share one. Hibernate's
 * ddl-auto=update never drops constraints, so remove the old unique constraint
 * on users.email from existing Postgres databases. Idempotent; no-op elsewhere.
 */
@Component
@Order(0)
public class EmailConstraintMigration implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(EmailConstraintMigration.class);

    private static final String DROP_EMAIL_UNIQUE = """
            DO $$
            DECLARE c record;
            BEGIN
              FOR c IN
                SELECT con.conname
                FROM pg_constraint con
                JOIN pg_class rel ON rel.oid = con.conrelid
                JOIN pg_attribute att ON att.attrelid = rel.oid AND att.attnum = ANY (con.conkey)
                WHERE rel.relname = 'users' AND con.contype = 'u'
                  AND att.attname = 'email' AND array_length(con.conkey, 1) = 1
              LOOP
                EXECUTE format('ALTER TABLE users DROP CONSTRAINT %I', c.conname);
              END LOOP;
            END $$;
            """;

    private final DataSource dataSource;

    public EmailConstraintMigration(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        try (Connection conn = dataSource.getConnection()) {
            if (!"PostgreSQL".equals(conn.getMetaData().getDatabaseProductName())) {
                return;
            }
        }
        new JdbcTemplate(dataSource).execute(DROP_EMAIL_UNIQUE);
        log.info("Ensured users.email has no unique constraint");
    }
}
