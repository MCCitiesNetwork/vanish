package com.minecraftcitiesnetwork.vanish.paper.storage.sqlite;

import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateEntity;
import com.minecraftcitiesnetwork.vanish.paper.storage.VanishStateMapper;
import java.util.List;
import java.util.UUID;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public interface SqliteVanishStateMapper extends VanishStateMapper {

    @Override
    @Select("""
            SELECT playerUuid, vanished, itemPickups
            FROM PlayerVanishState
            WHERE playerUuid = #{playerUuid}
            """)
    @ConstructorArgs({
            @Arg(column = "playerUuid", javaType = UUID.class),
            @Arg(column = "vanished", javaType = boolean.class),
            @Arg(column = "itemPickups", javaType = boolean.class)
    })
    @Nullable VanishStateEntity selectByUuid(@Param("playerUuid") @NotNull UUID playerUuid);

    @Override
    @Select("""
            SELECT playerUuid
            FROM PlayerVanishState
            WHERE vanished = 1
            """)
    @NotNull List<UUID> selectVanished();

    @Override
    @Insert("""
            INSERT INTO PlayerVanishState (playerUuid, vanished, itemPickups)
            VALUES (#{playerUuid}, #{vanished}, #{defaultItemPickups})
            ON CONFLICT (playerUuid) DO UPDATE
            SET vanished = excluded.vanished
            """)
    int upsertVanished(@Param("playerUuid") @NotNull UUID playerUuid,
                       @Param("vanished") boolean vanished,
                       @Param("defaultItemPickups") boolean defaultItemPickups);

    @Override
    @Insert("""
            INSERT INTO PlayerVanishState (playerUuid, vanished, itemPickups)
            VALUES (#{playerUuid}, #{defaultVanished}, #{itemPickups})
            ON CONFLICT (playerUuid) DO UPDATE
            SET itemPickups = excluded.itemPickups
            """)
    int upsertItemPickups(@Param("playerUuid") @NotNull UUID playerUuid,
                          @Param("itemPickups") boolean itemPickups,
                          @Param("defaultVanished") boolean defaultVanished);
}
