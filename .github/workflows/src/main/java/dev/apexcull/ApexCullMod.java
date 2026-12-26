package dev.apexcull;

import dev.apexcull.command.ApexCullCommands;
import dev.apexcull.config.ConfigManager;
import dev.apexcull.culling.CullingDiagnostics;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entrypoint executed on both integrated/dedicated servers and clients.
 *
 * <p>Only server-safe code (JSON config, server-side {@code /apexcull} command, and
 * mob tick diagnostics) is registered here — never reference client-only classes.
 */
public final class ApexCullMod implements ModInitializer {

    public static final String MOD_ID = "apexcull";
    public static final Logger LOGGER = LoggerFactory.getLogger("ApexCull");

    @Override
    public void onInitialize() {
        ConfigManager.load();

        // Register server/integrated-server `/apexcull` command tree
        CommandRegistrationCallback.EVENT.register(ApexCullCommands::register);

        // Rotate per-tick server diagnostics (throttled/frozen mob counters)
        ServerTickEvents.END_SERVER_TICK.register(server -> CullingDiagnostics.onEndServerTick());

        LOGGER.info("[ApexCull] Initialized (mob radius: {} blocks/meters, mode: {})",
                ConfigManager.get().mobRadiusBlocks,
                ConfigManager.get().mobMode);
    }
}
