package dev.apexcull.screen;

import dev.apexcull.config.ApexCullConfig;
import dev.apexcull.config.ConfigManager;
import dev.apexcull.culling.CullingEngine;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.CyclingButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

import java.util.function.DoubleConsumer;

/**
 * Built-in vanilla widget config screen used whenever Cloth Config is not installed
 * (or when opened directly via keybind {@code O} or {@code /apexcullc config}).
 *
 * <p>Uses standard Minecraft 1.21.11 {@link CyclingButtonWidget}, {@link SliderWidget}, and
 * {@link ButtonWidget} controls with zero external library dependencies. All ARGB colors use
 * full {@code 0xFF...} alpha as required since MC 1.21.6.
 */
public final class ApexCullConfigScreen extends Screen {

    private final Screen parent;
    private final ApexCullConfig staged;
    private int activeTab = 0;

    private static final String[] TAB_LABELS = {
            "Culling",
            "Underground",
            "Mob Radius",
            "HUD & Compat"
    };

    public ApexCullConfigScreen(Screen parent) {
        super(Text.translatable("apexcull.config.title"));
        this.parent = parent;
        this.staged = ConfigManager.get().copy();
    }

    @Override
    protected void init() {
        clearChildren();

        int centerX = this.width / 2;
        int tabWidth = 92;
        int tabSpacing = 6;
        int totalTabWidth = TAB_LABELS.length * tabWidth + (TAB_LABELS.length - 1) * tabSpacing;
        int tabStartX = centerX - totalTabWidth / 2;

        for (int i = 0; i < TAB_LABELS.length; i++) {
            final int idx = i;
            ButtonWidget tabBtn = ButtonWidget.builder(
                            Text.literal((i == activeTab ? "» " : "") + TAB_LABELS[i]),
                            btn -> {
                                activeTab = idx;
                                init();
                            })
                    .dimensions(tabStartX + i * (tabWidth + tabSpacing), 34, tabWidth, 20)
                    .build();
            tabBtn.active = (i != activeTab);
            addDrawableChild(tabBtn);
        }

        int colLeft = centerX - 155;
        int colRight = centerX + 5;
        int w = 150;
        int y = 66;
        int row = 24;

        switch (activeTab) {
            case 0 -> {
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.enabled)
                        .build(colLeft, y, w, 20, Text.literal("Mod Enabled"), (b, v) -> staged.enabled = v));
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.frustumCullingEnabled)
                        .build(colRight, y, w, 20, Text.literal("Frustum Cull"), (b, v) -> staged.frustumCullingEnabled = v));

                y += row;
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.rearCullingEnabled)
                        .build(colLeft, y, w, 20, Text.literal("Rear Cull"), (b, v) -> staged.rearCullingEnabled = v));
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.occlusionCullingEnabled)
                        .build(colRight, y, w, 20, Text.literal("Occlusion Rays"), (b, v) -> staged.occlusionCullingEnabled = v));

                y += row;
                addDrawableChild(intSlider(colLeft, y, w, "Rear FOV", staged.rearFovDegrees, 40, 175, "°",
                        v -> staged.rearFovDegrees = v));
                addDrawableChild(intSlider(colRight, y, w, "Turn Margin", staged.rearMarginDegrees, 0, 80, "°",
                        v -> staged.rearMarginDegrees = v));

                y += row;
                addDrawableChild(intSlider(colLeft, y, w, "Rear Safe Dist", staged.rearSafeDistance, 0, 32, " blk",
                        v -> staged.rearSafeDistance = v));
                addDrawableChild(intSlider(colRight, y, w, "Max Ray Dist", staged.maxOcclusionDistance, 8, 256, " blk",
                        v -> staged.maxOcclusionDistance = v));

                y += row;
                addDrawableChild(intSlider(colLeft, y, w, "Grace Frames", staged.occlusionGraceFrames, 0, 30, " f",
                        v -> staged.occlusionGraceFrames = (int) Math.round(v)));
                addDrawableChild(intSlider(colRight, y, w, "Cache TTL", staged.occlusionCacheFrames, 1, 20, " f",
                        v -> staged.occlusionCacheFrames = (int) Math.round(v)));
            }
            case 1 -> {
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.undergroundCullingEnabled)
                        .build(colLeft, y, w, 20, Text.literal("Cavity Cull"), (b, v) -> staged.undergroundCullingEnabled = v));
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.safeMode)
                        .build(colRight, y, w, 20, Text.literal("Safe Mode"), (b, v) -> staged.safeMode = v));

                y += row;
                addDrawableChild(intSlider(colLeft, y, w, "Scan Radius", staged.cavityMaxRadius, 8, 96, " blk",
                        v -> staged.cavityMaxRadius = (int) Math.round(v)));
                addDrawableChild(intSlider(colRight, y, w, "Refresh Ticks", staged.cavityRefreshTicks, 2, 100, " t",
                        v -> staged.cavityRefreshTicks = (int) Math.round(v)));

                y += row;
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.protectBeamBlockEntities)
                        .build(colLeft, y, w * 2 + 10, 20, Text.literal("Protect Beacons / End Gateways / Conduits"),
                                (b, v) -> staged.protectBeamBlockEntities = v));
            }
            case 2 -> {
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.mobOptimizationEnabled)
                        .build(colLeft, y, w, 20, Text.literal("Mob Optimize"), (b, v) -> staged.mobOptimizationEnabled = v));
                addDrawableChild(CyclingButtonWidget.<ApexCullConfig.MobOptimizationMode>builder(
                                mode -> Text.literal(mode.name()),
                                staged.mobMode)
                        .values(ApexCullConfig.MobOptimizationMode.values())
                        .build(colRight, y, w, 20, Text.literal("Mode"), (b, v) -> staged.mobMode = v));

                y += row;
                addDrawableChild(intSlider(colLeft, y, w, "Radius (blk=m)", staged.mobRadiusBlocks, 8, 256, " m",
                        v -> staged.mobRadiusBlocks = v));
                addDrawableChild(intSlider(colRight, y, w, "AI Interval", staged.mobThrottleIntervalTicks, 2, 40, " t",
                        v -> staged.mobThrottleIntervalTicks = (int) Math.round(v)));

                y += row;
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.preserveFallAndVoidSafety)
                        .build(colLeft, y, w, 20, Text.literal("Fall/Void Safe"), (b, v) -> staged.preserveFallAndVoidSafety = v));
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.clientRenderSkipBeyondRadius)
                        .build(colRight, y, w, 20, Text.literal("Client Skip"), (b, v) -> staged.clientRenderSkipBeyondRadius = v));

                y += row;
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.neverFreezeAggroedMobs)
                        .build(colLeft, y, w, 20, Text.literal("Protect Aggro"), (b, v) -> staged.neverFreezeAggroedMobs = v));
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.neverFreezeLeashedMobs)
                        .build(colRight, y, w, 20, Text.literal("Protect Leashed"), (b, v) -> staged.neverFreezeLeashedMobs = v));

                y += row;
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.neverFreezeNametaggedMobs)
                        .build(colLeft, y, w, 20, Text.literal("Protect Named"), (b, v) -> staged.neverFreezeNametaggedMobs = v));
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.neverFreezeTamedOrRiddenMobs)
                        .build(colRight, y, w, 20, Text.literal("Protect Tamed"), (b, v) -> staged.neverFreezeTamedOrRiddenMobs = v));
            }
            case 3 -> {
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.showDebugHud)
                        .build(colLeft, y, w, 20, Text.literal("Debug HUD"), (b, v) -> staged.showDebugHud = v));
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.disableOcclusionDuringIrisShadowPass)
                        .build(colRight, y, w, 20, Text.literal("Iris Shadow Safe"),
                                (b, v) -> staged.disableOcclusionDuringIrisShadowPass = v));

                y += row;
                addDrawableChild(CyclingButtonWidget.onOffBuilder(staged.disableOcclusionWithIrisShaderPack)
                        .build(colLeft, y, w * 2 + 10, 20, Text.literal("Disable Occlusion While Any Shader Pack Active"),
                                (b, v) -> staged.disableOcclusionWithIrisShaderPack = v));

                y += row + 6;
                addDrawableChild(ButtonWidget.builder(Text.literal("Hot-Reload config/apexcull.json"), btn -> {
                    ConfigManager.reload();
                    CullingEngine.invalidateCaches();
                    if (this.client != null) {
                        this.client.setScreen(new ApexCullConfigScreen(this.parent));
                    }
                }).dimensions(colLeft, y, w * 2 + 10, 20).build());
            }
        }

        // Bottom action bar
        int bottomY = this.height - 30;
        addDrawableChild(ButtonWidget.builder(Text.literal("Save & Close"), btn -> {
            ConfigManager.applyAndSave(staged);
            CullingEngine.invalidateCaches();
            close();
        }).dimensions(centerX - 155, bottomY, 150, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Cancel"), btn -> close())
                .dimensions(centerX + 5, bottomY, 150, 20).build());
    }

    private SliderWidget intSlider(
            int x, int y, int width, String label,
            double current, double min, double max, String unit,
            DoubleConsumer onChange
    ) {
        double norm = Math.max(0.0, Math.min(1.0, (current - min) / (max - min)));
        return new SliderWidget(x, y, width, 20,
                Text.literal(label + ": " + Math.round(current) + unit), norm) {
            @Override
            protected void updateMessage() {
                double val = min + this.value * (max - min);
                setMessage(Text.literal(label + ": " + Math.round(val) + unit));
            }

            @Override
            protected void applyValue() {
                double val = Math.round(min + this.value * (max - min));
                onChange.accept(val);
            }
        };
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float deltaTicks) {
        super.render(context, mouseX, mouseY, deltaTicks);
        context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 14, 0xFFFFFFFF);
        if (activeTab == 2) {
            context.drawCenteredTextWithShadow(
                    this.textRenderer,
                    Text.literal("Note: 1 Minecraft block = 1 meter. Lists edited in config/apexcull.json."),
                    this.width / 2,
                    this.height - 48,
                    0xFFAAAAAA
            );
        }
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(this.parent);
        }
    }
}
