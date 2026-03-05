package com.blackhole.mod.client;

import com.blackhole.mod.BlackHoleMod;
import com.blackhole.mod.entity.ModEntities;
import com.blackhole.mod.network.ModNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

@Environment(EnvType.CLIENT)
public class BlackHoleModClient implements ClientModInitializer {
    private static KeyBinding spawnWandKey;

    @Override
    public void onInitializeClient() {
        BlackHoleMod.LOGGER.info("Initializing Black Hole Mod Client!");

        // Register keybinding for K key
        spawnWandKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.blackholemod.spawn_wand",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_K,
                "key.blackholemod.category"
        ));

        // Register key press handler
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (spawnWandKey.wasPressed()) {
                if (client.player != null) {
                    ClientPlayNetworking.send(new ModNetworking.SpawnWandPayload());
                }
            }
        });

        // Register entity renderers
        EntityRendererRegistry.register(ModEntities.BLACK_HOLE, BlackHoleEntityRenderer::new);
        EntityRendererRegistry.register(ModEntities.MISSILE, MissileEntityRenderer::new);

        // Register world render event for laser beam
        WorldRenderEvents.AFTER_TRANSLUCENT.register(this::onWorldRender);

        // Register HUD render event for countdown
        HudRenderCallback.EVENT.register((context, tickCounter) -> {
            CountdownHudRenderer.render(context, tickCounter.getTickDelta(true));
        });

        BlackHoleMod.LOGGER.info("Black Hole Mod Client initialized!");
    }

    private void onWorldRender(WorldRenderContext context) {
        LaserBeamRenderer.renderLaserBeam(
                context.matrixStack(),
                context.consumers(),
                context.tickCounter().getTickDelta(true),
                context.camera()
        );
        LaserBeamRenderer.renderTargetReticle(
                context.matrixStack(),
                context.consumers(),
                context.tickCounter().getTickDelta(true),
                context.camera()
        );
    }
}
