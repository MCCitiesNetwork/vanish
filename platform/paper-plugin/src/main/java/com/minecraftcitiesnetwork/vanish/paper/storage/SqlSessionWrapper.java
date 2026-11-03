package com.minecraftcitiesnetwork.vanish.paper.storage;

import com.minecraftcitiesnetwork.vanish.paper.storage.sqlite.SqliteVanishStateMapper;
import org.apache.ibatis.session.SqlSession;
import org.jetbrains.annotations.NotNull;

/** Typed access to the mappers for one unit of work. Always used in try-with-resources. */
public final class SqlSessionWrapper implements AutoCloseable {

    private final SqlSession session;

    public SqlSessionWrapper(@NotNull SqlSession session) {
        this.session = session;
    }

    public @NotNull VanishStateMapper vanishStates() {
        return this.session.getMapper(SqliteVanishStateMapper.class);
    }

    public void commit() {
        this.session.commit();
    }

    @Override
    public void close() {
        this.session.close();
    }
}
