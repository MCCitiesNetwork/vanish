package com.minecraftcitiesnetwork.vanish.paper.storage.sqlite;

import com.minecraftcitiesnetwork.vanish.paper.storage.SqlSessionWrapper;
import com.minecraftcitiesnetwork.vanish.paper.storage.UUIDAsBin16Handler;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.UUID;
import java.util.logging.Logger;
import org.apache.ibatis.datasource.pooled.PooledDataSource;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.apache.ibatis.type.JdbcType;
import org.jetbrains.annotations.NotNull;

/** The plugin's SQLite file. Every call blocks: use it from the database executor only. */
public final class SqliteDatabase implements AutoCloseable {

    private final PooledDataSource dataSource;
    private final SqlSessionFactory sessionFactory;
    private final Logger logger;

    public SqliteDatabase(@NotNull Path file, @NotNull Logger logger) {
        this.dataSource = new PooledDataSource("org.sqlite.JDBC", "jdbc:sqlite:" + file.toAbsolutePath(), null, null);
        // SQLite allows one writer at a time. One pooled connection queues writers in the pool
        // instead of failing them with SQLITE_BUSY.
        this.dataSource.setPoolMaximumActiveConnections(1);
        this.dataSource.setPoolMaximumIdleConnections(1);
        this.logger = logger;
        Environment environment = new Environment("production", new JdbcTransactionFactory(), this.dataSource);
        Configuration configuration = new Configuration(environment);
        configuration.getTypeHandlerRegistry().register(UUID.class, JdbcType.OTHER, UUIDAsBin16Handler.class);
        // Every mapper is registered here, by hand.
        configuration.addMapper(SqliteVanishStateMapper.class);
        this.sessionFactory = new SqlSessionFactoryBuilder().build(configuration);
    }

    public void migrate() throws SQLException {
        new VanishSchemaMigrator().migrate(this.dataSource, Path.of("sql/migrations"),
                VanishSchemaMigrator.MIGRATIONS, SqliteDatabase.class.getClassLoader(), this.logger);
    }

    /** With {@code autoCommit} false, the caller commits; closing without a commit discards the work. */
    public @NotNull SqlSessionWrapper session(boolean autoCommit) {
        return new SqlSessionWrapper(this.sessionFactory.openSession(autoCommit));
    }

    @Override
    public void close() {
        this.dataSource.forceCloseAll();
    }
}
