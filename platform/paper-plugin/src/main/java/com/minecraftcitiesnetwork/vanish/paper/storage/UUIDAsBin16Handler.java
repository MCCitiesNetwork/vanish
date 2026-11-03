package com.minecraftcitiesnetwork.vanish.paper.storage;

import java.nio.ByteBuffer;
import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedTypes;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Stores a UUID as 16 bytes, because SQLite has no UUID column type. */
@MappedTypes(UUID.class)
public class UUIDAsBin16Handler extends BaseTypeHandler<UUID> {

    private static byte @NotNull [] toBytes(@NotNull UUID uuid) {
        ByteBuffer buffer = ByteBuffer.allocate(16);
        buffer.putLong(uuid.getMostSignificantBits());
        buffer.putLong(uuid.getLeastSignificantBits());
        return buffer.array();
    }

    private static @Nullable UUID fromBytes(byte @Nullable [] bytes) {
        if (bytes == null) {
            return null;
        }
        ByteBuffer buffer = ByteBuffer.wrap(bytes);
        return new UUID(buffer.getLong(), buffer.getLong());
    }

    @Override
    public void setNonNullParameter(@NotNull PreparedStatement ps, int i, @NotNull UUID parameter,
                                    @Nullable JdbcType jdbcType) throws SQLException {
        ps.setBytes(i, toBytes(parameter));
    }

    @Override
    public @Nullable UUID getNullableResult(@NotNull ResultSet rs, @NotNull String columnName) throws SQLException {
        return fromBytes(rs.getBytes(columnName));
    }

    @Override
    public @Nullable UUID getNullableResult(@NotNull ResultSet rs, int columnIndex) throws SQLException {
        return fromBytes(rs.getBytes(columnIndex));
    }

    @Override
    public @Nullable UUID getNullableResult(@NotNull CallableStatement cs, int columnIndex) throws SQLException {
        return fromBytes(cs.getBytes(columnIndex));
    }
}
