CREATE TABLE IF NOT EXISTS PlayerVanishState (
    playerUuid BLOB NOT NULL PRIMARY KEY,
    vanished INTEGER NOT NULL,
    itemPickups INTEGER NOT NULL
);
