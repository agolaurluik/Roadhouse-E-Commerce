package com.roadhousestrings.ecommerce_app.shared.security;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class SensitiveDataMigrationRunner implements ApplicationRunner {

    private final SensitiveDataMigrationService migrationService;

    public SensitiveDataMigrationRunner(SensitiveDataMigrationService migrationService) {
        this.migrationService = migrationService;
    }

    @Override
    public void run(ApplicationArguments args) {
        migrationService.migrateAllSensitiveData();
    }
}