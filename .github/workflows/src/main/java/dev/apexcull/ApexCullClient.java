package dev.apexcull;

import dev.apexcull.command.ApexCullClientCommands;
import dev.apexcull.config.ApexCullConfig;
import dev.apexcull.config.ConfigManager;
import dev.apexcull.culling.CullingEngine;
import dev.apexcull.hud.DebugHudOverlay;
import dev.apexcull.screen.ApexCullConfigScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/**
 * Client-only entrypoint for ApexCull.
 *
 * <p>Registers 1.21.11 {@link KeyBinding.Category}-based keybinds, the modern Fabric API
 * {@link HudElementRegistry} diagnostic HUD overlay, client-side {@code /apexcull} commands
 * (safe on vanilla multiplayer servers), and periodic cache maintenance.
 */
public final class ApexCullClient implements ClientModInitializer {

    /** 1.21.9+ requires a typed KeyBinding.Category instead of a raw translation string. */
    private static final KeyBinding.Category CATEGORY =
            KeyBinding.Category.create(Identifier.of(ApexCullMod.MOD_ID, "main"));

    private static KeyBinding toggleHudKey;
    private static KeyBinding openConfigKey;
    private static KeyBinding toggleEnabledKey;

    @Override
    public void onInitializeClient() {
        toggleHudKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.apexcull.toggle_hud",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_H,
                CATEGORY
        ));
        openConfigKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.apexcull.open_config",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_O,
                CATEGORY
        ));
        toggleEnabledKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.apexcull.toggle_enabled",
                InputUtil.Type.KEYSYM,
                InputUtil.UNKNOWN_KEY.getCode(),
                CATEGORY
        ));

        // Use HudElementRegistry (replaces deprecated HudRenderCallback in 1.21.6–1.21.11)
        HudElementRegistry.addLast(
                Identifier.of(ApexCullMod.MOD_ID, "debug_hud"),
                DebugHudOverlay::render
        );

        // Client commands run safely even on vanilla multiplayer servers where server mod is absent
        ClientCommandRegistrationCallback.EVENT.register(ApexCullClientCommands::register);

        // Poll keybinds and tick culling caches
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            CullingEngine.onClientTick(client);

            if (client.player == null) {
                return;
            }
            while (toggleHudKey.wasPressed()) {
                ApexCullConfig next = ConfigManager.get().copy();
                next.showDebugHud = !next.showDebugHud;
                ConfigManager.applyAndSave(next);
                client.player.sendMessage(
                        Text.literal("[ApexCull] Debug HUD: " + (next.showDebugHud ? "ON" : "OFF")),
                        true
                );
            }
            while (openConfigKey.wasPressed()) {
                client.setScreen(new ApexCullConfigScreen(client.currentScreen));
            }
            while (toggleEnabledKey.wasPressed()) {
                ApexCullConfig next = ConfigManager.get().copy();
                next.enabled = !next.enabled;
                ConfigManager.applyAndSave(next);
                client.player.sendMessage(
                        Text.literal("[ApexCull] Optimization: " + (next.enabled ? "ENABLED" : "DISABLED")),
                        true
                );
            }
        });
    }
}
