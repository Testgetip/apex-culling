package dev.apexcull.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import dev.apexcull.config.ApexCullConfig;
import dev.apexcull.config.ConfigManager;
import dev.apexcull.culling.CullingDiagnostics;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;

/**
 * Server / integrated-server command registration for {@code /apexcull}.
 *
 * <p>Uses Minecraft 1.21.11's {@link CommandManager#requirePermissionLevel} check
 * ({@code CommandManager.ADMINS_CHECK}) rather than the removed {@code hasPermissionLevel(int)}.
 */
public final class ApexCullCommands {

    private ApexCullCommands() {
    }

    public static void register(
            CommandDispatcher<ServerCommandSource> dispatcher,
            CommandRegistryAccess registryAccess,
            CommandManager.RegistrationEnvironment environment
    ) {
        dispatcher.register(CommandManager.literal("apexcull")
                .requires(CommandManager.requirePermissionLevel(CommandManager.GAMEMASTERS_CHECK))
                .then(CommandManager.literal("reload")
                        .executes(ctx -> {
                            boolean ok = ConfigManager.reload();
                            ctx.getSource().sendFeedback(
                                    () -> Text.literal(ok
                                            ? "[ApexCull] Config reloaded from config/apexcull.json."
                                            : "[ApexCull] Reload failed — check logs; corrupt file backed up."),
                                    true
                            );
                            return ok ? Command.SINGLE_SUCCESS : 0;
                        }))
                .then(CommandManager.literal("status")
                        .executes(ctx -> {
                            ApexCullConfig cfg = ConfigManager.get();
                            CullingDiagnostics.Snapshot s = CullingDiagnostics.snapshot();
                            String msg = String.format(
                                    "[ApexCull] enabled=%s | mobMode=%s (%.1f blocks/m) | frozen=%d | throttled=%d",
                                    cfg.enabled, cfg.mobMode, cfg.mobRadiusBlocks, s.frozenMobs(), s.throttledMobs()
                            );
                            ctx.getSource().sendFeedback(() -> Text.literal(msg), false);
                            return Command.SINGLE_SUCCESS;
                        }))
                .then(CommandManager.literal("toggle")
                        .executes(ctx -> {
                            ApexCullConfig next = ConfigManager.get().copy();
                            next.enabled = !next.enabled;
                            ConfigManager.applyAndSave(next);
                            ctx.getSource().sendFeedback(
                                    () -> Text.literal("[ApexCull] Master switch: " + (next.enabled ? "ON" : "OFF")),
                                    true
                            );
                            return Command.SINGLE_SUCCESS;
                        }))
        );
    }
}
