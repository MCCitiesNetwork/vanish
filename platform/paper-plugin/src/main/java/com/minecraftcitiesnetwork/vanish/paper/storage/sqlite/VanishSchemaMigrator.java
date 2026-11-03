package com.minecraftcitiesnetwork.vanish.paper.storage.sqlite;

import com.minecraftcitiesnetwork.pluginInfrastructure.sql.MigrationStep;
import com.minecraftcitiesnetwork.pluginInfrastructure.sql.SchemaMigrator;
import java.util.List;
import org.jetbrains.annotations.NotNull;

/** The version table is namespaced so another plugin sharing the database cannot read it as its own. */
public final class VanishSchemaMigrator extends SchemaMigrator {

    /** Adding a migration means adding the V*.sql file and a step here. The list is not discovered. */
    public static final List<MigrationStep> MIGRATIONS = List.of(
            new MigrationStep(1, "vanish state", "V1__vanish_state.sql")
    );

    @Override
    protected @NotNull String bootstrapDdl() {
        return """
                CREATE TABLE IF NOT EXISTS vanish_schema_version (
                    version INTEGER PRIMARY KEY,
                    description TEXT NOT NULL,
                    applied_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP
                )
                """;
    }

    @Override
    protected @NotNull String selectVersion() {
        return "SELECT COALESCE(MAX(version), 0) FROM vanish_schema_version";
    }

    @Override
    protected @NotNull String insertVersion() {
        return "INSERT INTO vanish_schema_version (version, description) VALUES (?, ?)";
    }
}
