package com.aethel.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import jakarta.annotation.PostConstruct;
import javax.sql.DataSource;

@Slf4j
@Configuration
@ConditionalOnProperty(name = "aethel.db.init", havingValue = "true", matchIfMissing = false)
public class DatabaseInitializer {

    private final DataSource dataSource;

    public DatabaseInitializer(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @PostConstruct
    public void init() {
        try {
            ClassPathResource resource = new ClassPathResource("db/schema-h2.sql");
            if (resource.exists()) {
                ScriptUtils.executeSqlScript(dataSource.getConnection(), resource);
                log.info("H2 database initialized (schema-h2.sql)");
            } else {
                log.warn("schema-h2.sql not found, skipping DB init");
            }
        } catch (Exception e) {
            log.error("H2 DB init failed: {}", e.getMessage());
        }
    }
}