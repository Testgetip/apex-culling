package dev.apexcull.hud;

import dev.apexcull.config.ApexCullConfig;
import dev.apexcull.config.ConfigManager;
import dev.apexcull.culling.CullingDiagnostics;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

/**
 * Toggleable diagnostic HUD overlay registered via Fabric API's {@code HudElementRegistry}.
 *
 * <p>Respects F1 ({@code options.hudHidden}) and F3 debug overlay, and uses full ARGB colors
 * ({@code 0xFF...}) as required in Minecraft 1.21.6–1.21.11.
 */
public final class DebugHudOverlay {

    private DebugHudOverlay() {
    }

    public static void render(DrawContext context, RenderTickCounter tickCounter) {
        ApexCullConfig cfg = ConfigManager.get();
        if (!cfg.showDebugHud) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden) {
            return;
        }
        if (client.getDebugHud() != null && client.getDebugHud().shouldShowDebugHud()) {
            return;
        }

        CullingDiagnostics.Snapshot s = CullingDiagnostics.snapshot();
        TextRenderer tr = client.textRenderer;

        String header = "ApexCull " + (cfg.enabled ? "[ACTIVE]" : "[PAUSED]");
        String line1 = String.format("Entities culled: %d / %d (frus:%d rear:%d occ:%d cav:%d rad:%d)",
                s.culledEntitiesTotal(), s.totalEntitiesEvaluated(),
                s.frustumCulledEntities(), s.rearCulledEntities(),
                s.occludedEntities(), s.cavityCulledEntities(), s.radiusSkippedEntities());
        String line2 = String.format("BlockEntities culled: %d (occluded:%d) | SubChunks culled: %d",
                s.culledBlockEntities(), s.occludedBlockEntities(), s.culledSubChunks());
        String line3 = String.format("Mobs [%s %.0f blk/m]: frozen=%d throttled=%d | Cave=%s",
                cfg.mobMode.name(), cfg.mobRadiusBlocks, s.frozenMobs(), s.throttledMobs(),
                s.cameraUnderground() ? "UNDERGROUND" : "OPEN");

        int linesCount = s.irisShadowBypassActive() ? 5 : 4;
        String line4 = "Iris shadow-pass bypass: ACTIVE (shadows preserved)";

        int maxWidth = Math.max(
                Math.max(tr.getWidth(header), tr.getWidth(line1)),
                Math.max(tr.getWidth(line2), tr.getWidth(line3))
        );
        if (s.irisShadowBypassActive()) {
            maxWidth = Math.max(maxWidth, tr.getWidth(line4));
        }

        int x = 6;
        int y = 6;
        int pad = 4;
        int lineH = 10;

        // Translucent dark slate background (full ARGB)
        context.fill(x - pad, y - pad, x + maxWidth + pad, y + linesCount * lineH + pad - 2, 0xA8101824);

        int headerColor = cfg.enabled ? 0xFF34D399 : 0xFFF59E0B;
        context.drawTextWithShadow(tr, header, x, y, headerColor);
        context.drawTextWithShadow(tr, line1, x, y + lineH, 0xFFE5E7EB);
        context.drawTextWithShadow(tr, line2, x, y + lineH * 2, 0xFFE5E7EB);
        context.drawTextWithShadow(tr, line3, x, y + lineH * 3, 0xFF93C5FD);
        if (s.irisShadowBypassActive()) {
            context.drawTextWithShadow(tr, line4, x, y + lineH * 4, 0xFFFBBF24);
        }
    }
}
