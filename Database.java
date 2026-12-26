package dev.vexline.crafttotems.database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import dev.vexline.crafttotems.CraftTotemsPlugin;
import dev.vexline.crafttotems.totem.TotemType;
import org.sqlite.JDBC;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class Database {
    private final CraftTotemsPlugin plugin;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "CraftTotems-SQLite");
        thread.setDaemon(true);
        return thread;
    });
    private HikariDataSource dataSource;

    public Database(CraftTotemsPlugin plugin) {
        this.plugin = plugin;
    }

    public void open() {
        plugin.getDataFolder().mkdirs();
        File file = new File(plugin.getDataFolder(), "crafttotems.db");

        HikariConfig config = new HikariConfig();
        config.setPoolName("CraftTotems-Hikari");
        config.setDriverClassName(JDBC.class.getName());
        config.setJdbcUrl("jdbc:sqlite:" + file.getAbsolutePath());
        config.setMaximumPoolSize(1);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(10_000);
        config.setInitializationFailTimeout(15_000);

        dataSource = new HikariDataSource(config);
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA journal_mode=WAL;");
            statement.execute("PRAGMA busy_timeout=5000;");
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS players (
                        uuid TEXT PRIMARY KEY,
                        name TEXT NOT NULL DEFAULT '',
                        totem_type TEXT,
                        tier INTEGER NOT NULL DEFAULT 1,
                        xp REAL NOT NULL DEFAULT 0,
                        instance_id TEXT NOT NULL,
                        awaiting_choice INTEGER NOT NULL DEFAULT 1,
                        last_rebirth INTEGER NOT NULL DEFAULT 0
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS discovered_biomes (
                        uuid TEXT NOT NULL,
                        biome_key TEXT NOT NULL,
                        PRIMARY KEY (uuid, biome_key)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS bloodfrost_drops (
                        season_key TEXT NOT NULL,
                        victim_uuid TEXT NOT NULL,
                        created_at INTEGER NOT NULL,
                        PRIMARY KEY (season_key, victim_uuid)
                    )
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS meta (
                        meta_key TEXT PRIMARY KEY,
                        meta_value TEXT
                    )
                    """);
        } catch (SQLException exception) {
            throw new IllegalStateException("Failed to initialize CraftTotems SQLite database", exception);
        }
    }

    private <T> CompletableFuture<T> supply(SqlSupplier<T> supplier) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return supplier.get();
            } catch (Exception exception) {
                throw new java.util.concurrent.CompletionException(exception);
            }
        }, executor);
    }

    private CompletableFuture<Void> run(SqlRunnable runnable) {
        return CompletableFuture.runAsync(() -> {
            try {
                runnable.run();
            } catch (Exception exception) {
                throw new java.util.concurrent.CompletionException(exception);
            }
        }, executor);
    }

    public CompletableFuture<PlayerProfile> loadProfile(UUID uuid, String playerName) {
        String generatedInstance = UUID.randomUUID().toString();
        return supply(() -> {
            try (Connection connection = dataSource.getConnection()) {
                try (PreparedStatement insert = connection.prepareStatement(
                        "INSERT OR IGNORE INTO players(uuid, name, totem_type, tier, xp, instance_id, awaiting_choice, last_rebirth) VALUES(?, ?, NULL, 1, 0, ?, 1, 0)")) {
                    insert.setString(1, uuid.toString());
                    insert.setString(2, playerName);
                    insert.setString(3, generatedInstance);
                    insert.executeUpdate();
                }
                try (PreparedStatement update = connection.prepareStatement("UPDATE players SET name = ? WHERE uuid = ?")) {
                    update.setString(1, playerName);
                    update.setString(2, uuid.toString());
                    update.executeUpdate();
                }

                TotemType type = null;
                int tier = 1;
                double xp = 0.0;
                UUID instanceId = UUID.fromString(generatedInstance);
                boolean awaitingChoice = true;
                long lastRebirth = 0L;

                try (PreparedStatement select = connection.prepareStatement(
                        "SELECT totem_type, tier, xp, instance_id, awaiting_choice, last_rebirth FROM players WHERE uuid = ?")) {
                    select.setString(1, uuid.toString());
                    try (ResultSet resultSet = select.executeQuery()) {
                        if (resultSet.next()) {
                            type = TotemType.fromString(resultSet.getString("totem_type"));
                            tier = Math.max(1, Math.min(4, resultSet.getInt("tier")));
                            xp = Math.max(0.0, resultSet.getDouble("xp"));
                            instanceId = UUID.fromString(resultSet.getString("instance_id"));
                            awaitingChoice = resultSet.getInt("awaiting_choice") == 1;
                            lastRebirth = resultSet.getLong("last_rebirth");
                        }
                    }
                }

                Set<String> biomes = new HashSet<>();
                try (PreparedStatement biomeSelect = connection.prepareStatement(
                        "SELECT biome_key FROM discovered_biomes WHERE uuid = ?")) {
                    biomeSelect.setString(1, uuid.toString());
                    try (ResultSet rs = biomeSelect.executeQuery()) {
                        while (rs.next()) {
                            biomes.add(rs.getString(1));
                        }
                    }
                }
                return new PlayerProfile(uuid, playerName, type, tier, xp, instanceId, awaitingChoice, lastRebirth, biomes);
            }
        });
    }

    public void saveProfile(PlayerProfile profile) {
        PlayerProfile snapshot = profile.copy();
        run(() -> {
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement("""
                         INSERT INTO players(uuid, name, totem_type, tier, xp, instance_id, awaiting_choice, last_rebirth)
                         VALUES(?, ?, ?, ?, ?, ?, ?, ?)
                         ON CONFLICT(uuid) DO UPDATE SET
                             name = excluded.name,
                             totem_type = excluded.totem_type,
                             tier = excluded.tier,
                             xp = excluded.xp,
                             instance_id = excluded.instance_id,
                             awaiting_choice = excluded.awaiting_choice,
                             last_rebirth = excluded.last_rebirth
                         """)) {
                statement.setString(1, snapshot.getUuid().toString());
                statement.setString(2, snapshot.getName());
                statement.setString(3, snapshot.getType() == null ? null : snapshot.getType().name());
                statement.setInt(4, snapshot.getTier());
                statement.setDouble(5, snapshot.getXp());
                statement.setString(6, snapshot.getInstanceId().toString());
                statement.setInt(7, snapshot.isAwaitingChoice() ? 1 : 0);
                statement.setLong(8, snapshot.getLastRebirthAt());
                statement.executeUpdate();
            }
        }).exceptionally(throwable -> {
            plugin.getLogger().warning("Failed to save profile " + snapshot.getUuid() + ": " + throwable.getMessage());
            return null;
        });
    }

    public void recordDiscoveredBiome(UUID uuid, String biomeKey) {
        run(() -> {
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                         "INSERT OR IGNORE INTO discovered_biomes(uuid, biome_key) VALUES(?, ?)")) {
                statement.setString(1, uuid.toString());
                statement.setString(2, biomeKey);
                statement.executeUpdate();
            }
        });
    }

    public CompletableFuture<Set<String>> loadBloodFrostDropKeys() {
        return supply(() -> {
            Set<String> keys = new HashSet<>();
            try (Connection connection = dataSource.getConnection();
                 Statement statement = connection.createStatement();
                 ResultSet rs = statement.executeQuery("SELECT season_key, victim_uuid FROM bloodfrost_drops")) {
                while (rs.next()) {
                    keys.add(rs.getString(1) + "|" + rs.getString(2));
                }
            }
            return keys;
        });
    }

    public void recordBloodFrostDrop(String seasonKey, UUID victimUuid) {
        run(() -> {
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                         "INSERT OR IGNORE INTO bloodfrost_drops(season_key, victim_uuid, created_at) VALUES(?, ?, ?)")) {
                statement.setString(1, seasonKey);
                statement.setString(2, victimUuid.toString());
                statement.setLong(3, System.currentTimeMillis());
                statement.executeUpdate();
            }
        });
    }

    public CompletableFuture<String> getMeta(String key) {
        return supply(() -> {
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement("SELECT meta_value FROM meta WHERE meta_key = ?")) {
                statement.setString(1, key);
                try (ResultSet rs = statement.executeQuery()) {
                    return rs.next() ? rs.getString(1) : null;
                }
            }
        });
    }

    public void setMeta(String key, String value) {
        run(() -> {
            try (Connection connection = dataSource.getConnection();
                 PreparedStatement statement = connection.prepareStatement(
                         "INSERT INTO meta(meta_key, meta_value) VALUES(?, ?) ON CONFLICT(meta_key) DO UPDATE SET meta_value = excluded.meta_value")) {
                statement.setString(1, key);
                statement.setString(2, value);
                statement.executeUpdate();
            }
        });
    }

    public void flush() {
        if (dataSource == null) return;
        try {
            executor.submit(() -> { }).get(10, TimeUnit.SECONDS);
        } catch (Exception exception) {
            plugin.getLogger().warning("Timed out while flushing SQLite tasks: " + exception.getMessage());
        }
    }

    public void close() {
        flush();
        executor.shutdown();
        try {
            executor.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }

    @FunctionalInterface
    private interface SqlSupplier<T> {
        T get() throws Exception;
    }

    @FunctionalInterface
    private interface SqlRunnable {
        void run() throws Exception;
    }
}
