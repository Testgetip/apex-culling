package dev.apexcull.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.apexcull.ApexCullMod;
import dev.apexcull.entity.MobProtection;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Handles loading, atomic saving, and hot-reloading of {@code config/apexcull.json}.
 *
 * <p>The active config reference is stored as {@code volatile} so render and server tick
 * threads always observe a consistent snapshot without lock contention.
 */
public final class ConfigManager {

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .disableHtmlEscaping()
            .create();

    private static final String FILE_NAME = "apexcull.json";

    private static volatile ApexCullConfig current = new ApexCullConfig();

    private ConfigManager() {
    }

    public static Path getConfigPath() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    /** Returns the active immutable-by-convention config snapshot. */
    public static ApexCullConfig get() {
        return current;
    }

    /** Initial load invoked during mod startup; creates default JSON if missing. */
    public static synchronized void load() {
        Path path = getConfigPath();
        if (Files.notExists(path)) {
            ApexCullConfig defaults = new ApexCullConfig();
            defaults.sanitize();
            applyAndSave(defaults);
            ApexCullMod.LOGGER.info("[ApexCull] Created default config at {}", path);
            return;
        }
        reload();
    }

    /**
     * Hot-reloads {@code config/apexcull.json} from disk.
     *
     * <p>If the file contains malformed JSON, a timestamp-free {@code .bak} copy is saved
     * instead of silently overwriting the user's file, and the last valid config (or defaults)
     * remains active.
     *
     * @return {@code true} if the config reloaded cleanly from disk, {@code false} on error.
     */
    public static synchronized boolean reload() {
        Path path = getConfigPath();
        if (Files.notExists(path)) {
            ApexCullConfig defaults = new ApexCullConfig();
            defaults.sanitize();
            applyAndSave(defaults);
            return true;
        }

        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            ApexCullConfig parsed = GSON.fromJson(reader, ApexCullConfig.class);
            if (parsed == null) {
                throw new JsonParseException("Config file parsed as null/empty JSON.");
            }
            parsed.sanitize();
            apply(parsed);
            ApexCullMod.LOGGER.info("[ApexCull] Reloaded config from {}", path);
            return true;
        } catch (IOException | JsonParseException ex) {
            ApexCullMod.LOGGER.error("[ApexCull] Failed to parse {}: {}", path, ex.getMessage());
            backupCorruptFile(path);
            return false;
        }
    }

    /** Replaces the active config snapshot and persists it atomically to disk. */
    public static synchronized void applyAndSave(ApexCullConfig newConfig) {
        newConfig.sanitize();
        apply(newConfig);
        save();
    }

    /** Persists the current active config atomically via a temp file + move. */
    public static synchronized void save() {
        Path path = getConfigPath();
        Path parent = path.getParent();
        Path temp = parent.resolve(FILE_NAME + ".tmp");

        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                GSON.toJson(current, writer);
            }
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            ApexCullMod.LOGGER.error("[ApexCull] Failed to save config to {}: {}", path, ex.getMessage());
        }
    }

    private static void apply(ApexCullConfig cfg) {
        current = cfg;
        MobProtection.rebuildCaches(cfg);
    }

    private static void backupCorruptFile(Path path) {
        Path backup = path.resolveSibling(FILE_NAME + ".bak");
        try {
            Files.copy(path, backup, StandardCopyOption.REPLACE_EXISTING);
            ApexCullMod.LOGGER.warn("[ApexCull] Backed up unreadable config to {}", backup);
        } catch (IOException ex) {
            ApexCullMod.LOGGER.warn("[ApexCull] Could not back up corrupt config: {}", ex.getMessage());
        }
    }
}
