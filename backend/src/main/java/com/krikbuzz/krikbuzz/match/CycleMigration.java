package com.krikbuzz.krikbuzz.match;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@DependsOn("entityManagerFactory")
public class CycleMigration implements InitializingBean {

    private final JdbcTemplate jdbcTemplate;

    public CycleMigration(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void afterPropertiesSet() {

        jdbcTemplate.execute("""
            ALTER TABLE krikbuzz.matches
            ADD COLUMN IF NOT EXISTS cycle_number INTEGER
            """);

        jdbcTemplate.execute("""
            ALTER TABLE krikbuzz.balls
            ADD COLUMN IF NOT EXISTS cycle_number INTEGER
            """);

        jdbcTemplate.execute("""
            ALTER TABLE krikbuzz.predictions
            ADD COLUMN IF NOT EXISTS cycle_number INTEGER
            """);

        jdbcTemplate.execute("""
            UPDATE krikbuzz.matches
            SET cycle_number = 1
            WHERE cycle_number IS NULL
            """);

        jdbcTemplate.execute("""
            UPDATE krikbuzz.balls
            SET cycle_number = 1
            WHERE cycle_number IS NULL
            """);

        jdbcTemplate.execute("""
            UPDATE krikbuzz.predictions
            SET cycle_number = 1
            WHERE cycle_number IS NULL
            """);

        jdbcTemplate.execute("""
            ALTER TABLE krikbuzz.matches
            ALTER COLUMN cycle_number SET DEFAULT 1,
            ALTER COLUMN cycle_number SET NOT NULL
            """);

        jdbcTemplate.execute("""
            ALTER TABLE krikbuzz.balls
            ALTER COLUMN cycle_number SET DEFAULT 1,
            ALTER COLUMN cycle_number SET NOT NULL
            """);

        jdbcTemplate.execute("""
            ALTER TABLE krikbuzz.predictions
            ALTER COLUMN cycle_number SET DEFAULT 1,
            ALTER COLUMN cycle_number SET NOT NULL
            """);

        jdbcTemplate.execute("""
            DO $$
            DECLARE c RECORD;
            DECLARE cols TEXT[];
            DECLARE new_constraint_exists BOOLEAN := FALSE;
            BEGIN
                FOR c IN
                    SELECT conname, conkey
                    FROM pg_constraint
                    WHERE conrelid = 'krikbuzz.predictions'::regclass
                    AND contype = 'u'
                LOOP
                    SELECT array_agg(a.attname ORDER BY u.ord)
                    INTO cols
                    FROM unnest(c.conkey) WITH ORDINALITY AS u(attnum, ord)
                    JOIN pg_attribute a
                      ON a.attrelid = 'krikbuzz.predictions'::regclass
                     AND a.attnum = u.attnum;

                    IF cols = ARRAY[
                        'match_id',
                        'user_email',
                        'innings',
                        'over_number'
                    ]::TEXT[] THEN
                        EXECUTE format(
                            'ALTER TABLE krikbuzz.predictions DROP CONSTRAINT %I',
                            c.conname
                        );
                    ELSIF cols = ARRAY[
                        'match_id',
                        'user_email',
                        'cycle_number',
                        'innings',
                        'over_number'
                    ]::TEXT[] THEN
                        new_constraint_exists := TRUE;
                    END IF;
                END LOOP;

                IF NOT new_constraint_exists THEN
                    ALTER TABLE krikbuzz.predictions
                    ADD CONSTRAINT uk_predictions_cycle
                    UNIQUE (
                        match_id,
                        user_email,
                        cycle_number,
                        innings,
                        over_number
                    );
                END IF;
            END $$;
            """);
    }
}