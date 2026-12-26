package dev.apexcull.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import dev.apexcull.config.ApexCullConfig;
import dev.apexcull.config.ConfigManager;
import dev.apexcull.culling.CullingDiagnostics;
import dev.apexcull.culling.CullingEngine;
import dev.apexcull.screen.ApexCullConfigScreen;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.MinecraftClient;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.text.Text;

/**
 * Client-side command tree registered under {@code /apexcull-client} and {@code /apexcull}
 * fallback so players can hot-reload, toggle the debug HUD, or open the config screen even
 * when connected to vanilla multiplayer servers without ApexCull installed server-side.
 *
 * <p>Note: On servers that DO have ApexCull installed, {@code /apexcull reload} invokes the
 * server handler (which shares the same config file in singleplayer); {@code /apexcullc}
 * always executes strictly on the client.
 */
public final class ApexCullClientCommands {

    private ApexCullClientCommands() {
    }

    public static void register(
            CommandDispatcher<FabricClientCommandSource> dispatcher,
            CommandRegistryAccess registryAccess
    ) {
        dispatcher.register(ClientCommandManager.literal("apexcullc")
                .then(ClientCommandManager.literal("reload")
                        .executes(ctx -> {
                            boolean ok = ConfigManager.reload();
                            CullingEngine.invalidateCaches();
                            ctx.getSource().sendFeedback(Text.literal(ok
                                    ? "[ApexCull] Client config reloaded & caches invalidated."
                                    : "[ApexCull] Client reload failed — see latest.log (backup created)."));
                            return ok ? Command.SINGLE_SUCCESS : 0;
                        }))
                .then(ClientCommandManager.literal("hud")
                        .executes(ctx -> {
                            ApexCullConfig next = ConfigManager.get().copy();
                            next.showDebugHud = !next.showDebugHud;
                            ConfigManager.applyAndSave(next);
                            ctx.getSource().sendFeedback(Text.literal(
                                    "[ApexCull] Debug HUD: " + (next.showDebugHud ? "ON" : "OFF")));
                            return Command.SINGLE_SUCCESS;
                        }))
                .then(ClientCommandManager.literal("status")
                        .executes(ctx -> {
                            CullingDiagnostics.Snapshot s = CullingDiagnostics.snapshot();
                            ctx.getSource().sendFeedback(Text.literal(String.format(
                                    "[ApexCull] Culled E=%d (rear=%d occ=%d cav=%d) | BE=%d | SubChunks=%d | Mobs F=%d T=%d",
                                    s.culledEntitiesTotal(), s.rearCulledEntities(), s.occludedEntities(),
                                    s.cavityCulledEntities(), s.culledBlockEntities(), s.culledSubChunks(),
                                    s.frozenMobs(), s.throttledMobs()
                            )));
                            return Command.SINGLE_SUCCESS;
                        }))
                .then(ClientCommandManager.literal("config")
                        .executes(ctx -> {
                            MinecraftClient client = MinecraftClient.getInstance();
                            client.send(() -> client.setScreen(new ApexCullConfigScreen(client.currentScreen)));
                            return Command.SINGLE_SUCCESS;
                        }))
        );
    }
}
