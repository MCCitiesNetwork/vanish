package com.minecraftcitiesnetwork.vanish.paper.storage;

import com.minecraftcitiesnetwork.vanish.paper.storage.sqlite.SqliteDatabase;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VanishStateRepositoryTest {

    private static final UUID ALEX = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SAM = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @TempDir
    Path folder;

    private SqliteDatabase database;
    private VanishStateRepository repository;

    @BeforeEach
    void openDatabase() throws SQLException {
        this.database = new SqliteDatabase(this.folder.resolve("vanish.db"), Logger.getLogger("test"));
        this.database.migrate();
        // Runnable::run executes the "async" work inline, so every future is already complete.
        this.repository = new VanishStateRepository(this.database, Runnable::run);
    }

    @AfterEach
    void closeDatabase() {
        this.database.close();
    }

    @Test
    void anUnknownPlayerHasNoRow() {
        Assertions.assertEquals(Optional.empty(), this.repository.find(ALEX).join());
    }

    @Test
    void savingVanishCreatesARowWithTheDefaultPickupSetting() {
        this.repository.saveVanished(ALEX, true, false).join();
        Assertions.assertEquals(Optional.of(new VanishStateEntity(ALEX, true, false)), this.repository.find(ALEX).join());
    }

    @Test
    void savingVanishAgainKeepsThePickupSetting() {
        this.repository.saveItemPickups(ALEX, true, false).join();
        this.repository.saveVanished(ALEX, true, false).join();
        Assertions.assertEquals(Optional.of(new VanishStateEntity(ALEX, true, true)), this.repository.find(ALEX).join());
    }

    @Test
    void savingPickupsKeepsTheVanishState() {
        this.repository.saveVanished(ALEX, true, false).join();
        this.repository.saveItemPickups(ALEX, true, false).join();
        Assertions.assertEquals(Optional.of(new VanishStateEntity(ALEX, true, true)), this.repository.find(ALEX).join());
    }

    @Test
    void onlyVanishedPlayersAreListed() {
        this.repository.saveVanished(ALEX, true, false).join();
        this.repository.saveVanished(SAM, false, false).join();
        Assertions.assertEquals(Set.of(ALEX), this.repository.vanishedPlayers().join());
    }

    @Test
    void migratingTwiceIsHarmless() throws SQLException {
        this.repository.saveVanished(ALEX, true, false).join();
        this.database.migrate();
        Assertions.assertEquals(Set.of(ALEX), this.repository.vanishedPlayers().join());
    }
}
