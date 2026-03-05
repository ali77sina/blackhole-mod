package com.blackhole.mod.client;

import com.blackhole.mod.item.ModItems;
import com.blackhole.mod.item.NukeLauncherItem;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

@Environment(EnvType.CLIENT)
public class LaserBeamRenderer {

    public static void renderLaserBeam(MatrixStack matrices, VertexConsumerProvider vertexConsumers, 
                                        float tickDelta, Camera camera) {
        MinecraftClient client = MinecraftClient.getInstance();
        PlayerEntity player = client.player;
        
        if (player == null) return;
        
        // Only render if holding the nuke launcher
        if (!player.getMainHandStack().isOf(ModItems.NUKE_LAUNCHER) && 
            !player.getOffHandStack().isOf(ModItems.NUKE_LAUNCHER)) {
            return;
        }

        Vec3d cameraPos = camera.getPos();
        Vec3d playerEyePos = player.getEyePos();
        Vec3d targetPos = NukeLauncherItem.getTargetPosition(player, player.getWorld());

        // Transform to camera space
        Vec3d start = playerEyePos.subtract(cameraPos);
        Vec3d end = targetPos.subtract(cameraPos);

        // Offset start slightly forward and down so it looks like it comes from the item
        Vec3d lookVec = player.getRotationVector();
        Vec3d rightVec = lookVec.crossProduct(new Vec3d(0, 1, 0)).normalize();
        start = start.add(lookVec.multiply(0.5)).add(rightVec.multiply(0.3)).add(0, -0.2, 0);

        matrices.push();

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // Get the buffer for lines
        VertexConsumer buffer = vertexConsumers.getBuffer(RenderLayer.getLines());
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        // Render multiple lines for thickness effect
        float beamWidth = 0.02f;
        
        // Core beam (bright red)
        renderBeamLine(buffer, matrix, start, end, 1.0f, 0.0f, 0.0f, 1.0f);
        
        // Outer glow lines
        for (int i = 0; i < 4; i++) {
            double angle = i * Math.PI / 2;
            Vec3d offset = new Vec3d(
                    Math.cos(angle) * beamWidth,
                    Math.sin(angle) * beamWidth,
                    0
            );
            renderBeamLine(buffer, matrix, start.add(offset), end.add(offset), 1.0f, 0.3f, 0.3f, 0.5f);
        }

        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();

        matrices.pop();
    }

    private static void renderBeamLine(VertexConsumer buffer, Matrix4f matrix, 
                                        Vec3d start, Vec3d end, 
                                        float r, float g, float b, float a) {
        buffer.vertex(matrix, (float) start.x, (float) start.y, (float) start.z)
                .color(r, g, b, a)
                .normal(0, 1, 0);
        buffer.vertex(matrix, (float) end.x, (float) end.y, (float) end.z)
                .color(r, g, b, a)
                .normal(0, 1, 0);
    }

    public static void renderTargetReticle(MatrixStack matrices, VertexConsumerProvider vertexConsumers,
                                           float tickDelta, Camera camera) {
        MinecraftClient client = MinecraftClient.getInstance();
        PlayerEntity player = client.player;

        if (player == null) return;

        if (!player.getMainHandStack().isOf(ModItems.NUKE_LAUNCHER) &&
                !player.getOffHandStack().isOf(ModItems.NUKE_LAUNCHER)) {
            return;
        }

        Vec3d cameraPos = camera.getPos();
        Vec3d targetPos = NukeLauncherItem.getTargetPosition(player, player.getWorld());
        Vec3d renderPos = targetPos.subtract(cameraPos);

        matrices.push();
        matrices.translate(renderPos.x, renderPos.y + 0.1, renderPos.z);

        // Rotate reticle to face up
        float time = (player.age + tickDelta) * 0.1f;

        VertexConsumer buffer = vertexConsumers.getBuffer(RenderLayer.getLines());
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        // Draw rotating target reticle
        float size = 1.0f;
        int segments = 32;

        // Outer circle
        for (int i = 0; i < segments; i++) {
            float angle1 = (float) (i * Math.PI * 2 / segments) + time;
            float angle2 = (float) ((i + 1) * Math.PI * 2 / segments) + time;

            float x1 = (float) Math.cos(angle1) * size;
            float z1 = (float) Math.sin(angle1) * size;
            float x2 = (float) Math.cos(angle2) * size;
            float z2 = (float) Math.sin(angle2) * size;

            buffer.vertex(matrix, x1, 0, z1).color(1.0f, 0.0f, 0.0f, 0.8f).normal(0, 1, 0);
            buffer.vertex(matrix, x2, 0, z2).color(1.0f, 0.0f, 0.0f, 0.8f).normal(0, 1, 0);
        }

        // Cross hairs
        buffer.vertex(matrix, -size, 0, 0).color(1.0f, 0.0f, 0.0f, 1.0f).normal(0, 1, 0);
        buffer.vertex(matrix, size, 0, 0).color(1.0f, 0.0f, 0.0f, 1.0f).normal(0, 1, 0);
        buffer.vertex(matrix, 0, 0, -size).color(1.0f, 0.0f, 0.0f, 1.0f).normal(0, 1, 0);
        buffer.vertex(matrix, 0, 0, size).color(1.0f, 0.0f, 0.0f, 1.0f).normal(0, 1, 0);

        matrices.pop();
    }
}
