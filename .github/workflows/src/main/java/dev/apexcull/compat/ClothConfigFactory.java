package dev.apexcull.compat;

import dev.apexcull.config.ApexCullConfig;
import dev.apexcull.config.ConfigManager;
import dev.apexcull.culling.CullingEngine;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;

/**
 * Optional Cloth Config screen builder.
 *
 * <p>Isolated in its own class so {@code me.shedaniel.clothconfig2.*} is ONLY classloaded
 * when Cloth Config is installed. All edits write to a staged copy and save atomically to
 * {@code config/apexcull.json}.
 */
public final class ClothConfigFactory {

    private ClothConfigFactory() {
    }

    public static Screen create(Screen parent) {
        ApexCullConfig staged = ConfigManager.get().copy();
        ApexCullConfig defaults = new ApexCullConfig();

        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Text.translatable("apexcull.config.title"))
                .setSavingRunnable(() -> {
                    ConfigManager.applyAndSave(staged);
                    CullingEngine.invalidateCaches();
                });

        ConfigEntryBuilder eb = builder.entryBuilder();

        // Category 1: Frustum & Occlusion
        ConfigCategory culling = builder.getOrCreateCategory(Text.translatable("apexcull.config.category.culling"));
        culling.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.enabled"), staged.enabled)
                .setDefaultValue(defaults.enabled)
                .setTooltip(Text.translatable("apexcull.config.enabled.tooltip"))
                .setSaveConsumer(val -> staged.enabled = val)
                .build());
        culling.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.frustum_culling"), staged.frustumCullingEnabled)
                .setDefaultValue(defaults.frustumCullingEnabled)
                .setTooltip(Text.translatable("apexcull.config.frustum_culling.tooltip"))
                .setSaveConsumer(val -> staged.frustumCullingEnabled = val)
                .build());
        culling.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.rear_culling"), staged.rearCullingEnabled)
                .setDefaultValue(defaults.rearCullingEnabled)
                .setTooltip(Text.translatable("apexcull.config.rear_culling.tooltip"))
                .setSaveConsumer(val -> staged.rearCullingEnabled = val)
                .build());
        culling.addEntry(eb.startIntSlider(Text.translatable("apexcull.config.rear_fov_degrees"),
                        (int) Math.round(staged.rearFovDegrees), 40, 175)
                .setDefaultValue((int) Math.round(defaults.rearFovDegrees))
                .setTooltip(Text.translatable("apexcull.config.rear_fov_degrees.tooltip"))
                .setSaveConsumer(val -> staged.rearFovDegrees = val)
                .build());
        culling.addEntry(eb.startIntSlider(Text.translatable("apexcull.config.rear_margin_degrees"),
                        (int) Math.round(staged.rearMarginDegrees), 0, 80)
                .setDefaultValue((int) Math.round(defaults.rearMarginDegrees))
                .setTooltip(Text.translatable("apexcull.config.rear_margin_degrees.tooltip"))
                .setSaveConsumer(val -> staged.rearMarginDegrees = val)
                .build());
        culling.addEntry(eb.startIntSlider(Text.translatable("apexcull.config.rear_safe_distance"),
                        (int) Math.round(staged.rearSafeDistance), 0, 32)
                .setDefaultValue((int) Math.round(defaults.rearSafeDistance))
                .setTooltip(Text.translatable("apexcull.config.rear_safe_distance.tooltip"))
                .setSaveConsumer(val -> staged.rearSafeDistance = val)
                .build());
        culling.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.occlusion_culling"), staged.occlusionCullingEnabled)
                .setDefaultValue(defaults.occlusionCullingEnabled)
                .setTooltip(Text.translatable("apexcull.config.occlusion_culling.tooltip"))
                .setSaveConsumer(val -> staged.occlusionCullingEnabled = val)
                .build());
        culling.addEntry(eb.startIntSlider(Text.translatable("apexcull.config.max_occlusion_distance"),
                        (int) Math.round(staged.maxOcclusionDistance), 8, 256)
                .setDefaultValue((int) Math.round(defaults.maxOcclusionDistance))
                .setTooltip(Text.translatable("apexcull.config.max_occlusion_distance.tooltip"))
                .setSaveConsumer(val -> staged.maxOcclusionDistance = val)
                .build());
        culling.addEntry(eb.startIntSlider(Text.translatable("apexcull.config.occlusion_grace_frames"),
                        staged.occlusionGraceFrames, 0, 30)
                .setDefaultValue(defaults.occlusionGraceFrames)
                .setTooltip(Text.translatable("apexcull.config.occlusion_grace_frames.tooltip"))
                .setSaveConsumer(val -> staged.occlusionGraceFrames = val)
                .build());
        culling.addEntry(eb.startIntSlider(Text.translatable("apexcull.config.occlusion_cache_frames"),
                        staged.occlusionCacheFrames, 1, 20)
                .setDefaultValue(defaults.occlusionCacheFrames)
                .setTooltip(Text.translatable("apexcull.config.occlusion_cache_frames.tooltip"))
                .setSaveConsumer(val -> staged.occlusionCacheFrames = val)
                .build());

        // Category 2: Underground & Safety
        ConfigCategory underground = builder.getOrCreateCategory(Text.translatable("apexcull.config.category.underground"));
        underground.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.underground_culling"), staged.undergroundCullingEnabled)
                .setDefaultValue(defaults.undergroundCullingEnabled)
                .setTooltip(Text.translatable("apexcull.config.underground_culling.tooltip"))
                .setSaveConsumer(val -> staged.undergroundCullingEnabled = val)
                .build());
        underground.addEntry(eb.startIntSlider(Text.translatable("apexcull.config.cavity_max_radius"),
                        staged.cavityMaxRadius, 8, 96)
                .setDefaultValue(defaults.cavityMaxRadius)
                .setTooltip(Text.translatable("apexcull.config.cavity_max_radius.tooltip"))
                .setSaveConsumer(val -> staged.cavityMaxRadius = val)
                .build());
        underground.addEntry(eb.startIntSlider(Text.translatable("apexcull.config.cavity_refresh_ticks"),
                        staged.cavityRefreshTicks, 2, 100)
                .setDefaultValue(defaults.cavityRefreshTicks)
                .setTooltip(Text.translatable("apexcull.config.cavity_refresh_ticks.tooltip"))
                .setSaveConsumer(val -> staged.cavityRefreshTicks = val)
                .build());
        underground.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.safe_mode"), staged.safeMode)
                .setDefaultValue(defaults.safeMode)
                .setTooltip(Text.translatable("apexcull.config.safe_mode.tooltip"))
                .setSaveConsumer(val -> staged.safeMode = val)
                .build());
        underground.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.always_render_block_entities_in_beacon_beam"), staged.protectBeamBlockEntities)
                .setDefaultValue(defaults.protectBeamBlockEntities)
                .setTooltip(Text.translatable("apexcull.config.always_render_block_entities_in_beacon_beam.tooltip"))
                .setSaveConsumer(val -> staged.protectBeamBlockEntities = val)
                .build());

        // Category 3: Mob Radius Throttling & Freezing
        ConfigCategory mobs = builder.getOrCreateCategory(Text.translatable("apexcull.config.category.mob_throttle"));
        mobs.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.mob_optimization"), staged.mobOptimizationEnabled)
                .setDefaultValue(defaults.mobOptimizationEnabled)
                .setTooltip(Text.translatable("apexcull.config.mob_optimization.tooltip"))
                .setSaveConsumer(val -> staged.mobOptimizationEnabled = val)
                .build());
        mobs.addEntry(eb.startIntSlider(Text.translatable("apexcull.config.mob_radius"),
                        (int) Math.round(staged.mobRadiusBlocks), 8, 256)
                .setDefaultValue((int) Math.round(defaults.mobRadiusBlocks))
                .setTooltip(Text.translatable("apexcull.config.mob_radius.tooltip"))
                .setSaveConsumer(val -> staged.mobRadiusBlocks = val)
                .build());
        mobs.addEntry(eb.startEnumSelector(Text.translatable("apexcull.config.mob_mode"),
                        ApexCullConfig.MobOptimizationMode.class, staged.mobMode)
                .setDefaultValue(defaults.mobMode)
                .setTooltip(Text.translatable("apexcull.config.mob_mode.tooltip"))
                .setSaveConsumer(val -> staged.mobMode = val)
                .build());
        mobs.addEntry(eb.startIntSlider(Text.translatable("apexcull.config.mob_throttle_interval"),
                        staged.mobThrottleIntervalTicks, 2, 40)
                .setDefaultValue(defaults.mobThrottleIntervalTicks)
                .setTooltip(Text.translatable("apexcull.config.mob_throttle_interval.tooltip"))
                .setSaveConsumer(val -> staged.mobThrottleIntervalTicks = val)
                .build());
        mobs.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.preserve_fall_and_void_safety"), staged.preserveFallAndVoidSafety)
                .setDefaultValue(defaults.preserveFallAndVoidSafety)
                .setTooltip(Text.translatable("apexcull.config.preserve_fall_and_void_safety.tooltip"))
                .setSaveConsumer(val -> staged.preserveFallAndVoidSafety = val)
                .build());
        mobs.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.client_render_skip_beyond_radius"), staged.clientRenderSkipBeyondRadius)
                .setDefaultValue(defaults.clientRenderSkipBeyondRadius)
                .setTooltip(Text.translatable("apexcull.config.client_render_skip_beyond_radius.tooltip"))
                .setSaveConsumer(val -> staged.clientRenderSkipBeyondRadius = val)
                .build());
        mobs.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.never_freeze_aggro"), staged.neverFreezeAggroedMobs)
                .setDefaultValue(defaults.neverFreezeAggroedMobs)
                .setSaveConsumer(val -> staged.neverFreezeAggroedMobs = val)
                .build());
        mobs.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.never_freeze_leashed"), staged.neverFreezeLeashedMobs)
                .setDefaultValue(defaults.neverFreezeLeashedMobs)
                .setSaveConsumer(val -> staged.neverFreezeLeashedMobs = val)
                .build());
        mobs.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.never_freeze_named"), staged.neverFreezeNametaggedMobs)
                .setDefaultValue(defaults.neverFreezeNametaggedMobs)
                .setSaveConsumer(val -> staged.neverFreezeNametaggedMobs = val)
                .build());
        mobs.addEntry(eb.startStrList(Text.literal("Protected Entity IDs (never freeze/cull)"),
                        new ArrayList<>(staged.entityProtectedIds))
                .setDefaultValue(new ArrayList<>(defaults.entityProtectedIds))
                .setSaveConsumer(list -> staged.entityProtectedIds = new ArrayList<>(list))
                .build());
        mobs.addEntry(eb.startStrList(Text.literal("Mob Optimization Whitelist (empty = all)"),
                        new ArrayList<>(staged.mobOptimizationWhitelist))
                .setDefaultValue(new ArrayList<>(defaults.mobOptimizationWhitelist))
                .setSaveConsumer(list -> staged.mobOptimizationWhitelist = new ArrayList<>(list))
                .build());

        // Category 4: Diagnostics & Compatibility
        ConfigCategory diag = builder.getOrCreateCategory(Text.translatable("apexcull.config.category.diagnostics"));
        diag.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.debug_hud"), staged.showDebugHud)
                .setDefaultValue(defaults.showDebugHud)
                .setTooltip(Text.translatable("apexcull.config.debug_hud.tooltip"))
                .setSaveConsumer(val -> staged.showDebugHud = val)
                .build());
        diag.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.disable_occlusion_with_iris_shaders"),
                        staged.disableOcclusionDuringIrisShadowPass)
                .setDefaultValue(defaults.disableOcclusionDuringIrisShadowPass)
                .setTooltip(Text.translatable("apexcull.config.disable_occlusion_with_iris_shaders.tooltip"))
                .setSaveConsumer(val -> staged.disableOcclusionDuringIrisShadowPass = val)
                .build());
        diag.addEntry(eb.startBooleanToggle(Text.translatable("apexcull.config.disable_culling_with_iris_pack"),
                        staged.disableOcclusionWithIrisShaderPack)
                .setDefaultValue(defaults.disableOcclusionWithIrisShaderPack)
                .setTooltip(Text.translatable("apexcull.config.disable_culling_with_iris_pack.tooltip"))
                .setSaveConsumer(val -> staged.disableOcclusionWithIrisShaderPack = val)
                .build());

        return builder.build();
    }
}
