package com.blackhole.mod.client;

import com.blackhole.mod.entity.MissileEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;

import java.util.List;

@Environment(EnvType.CLIENT)
public class CountdownHudRenderer {

    public static void render(DrawContext context, float tickDelta) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null) return;

        // Find any nearby missiles
        Box searchBox = client.player.getBoundingBox().expand(200);
        List<MissileEntity> missiles = client.world.getEntitiesByClass(
                MissileEntity.class, searchBox, e -> true);

        if (missiles.isEmpty()) return;

        // Get the closest missile
        MissileEntity closestMissile = null;
        double closestDist = Double.MAX_VALUE;
        for (MissileEntity missile : missiles) {
            double dist = missile.squaredDistanceTo(client.player);
            if (dist < closestDist) {
                closestDist = dist;
                closestMissile = missile;
            }
        }

        if (closestMissile == null) return;

        int countdown = closestMissile.getCountdown();
        
        // Render countdown in center of screen
        TextRenderer textRenderer = client.textRenderer;
        int screenWidth = client.getWindow().getScaledWidth();
        int screenHeight = client.getWindow().getScaledHeight();

        String countdownText = String.valueOf(countdown);
        if (countdown <= 0) {
            countdownText = "IMPACT!";
        }

        // Calculate text size (make it big)
        float scale = countdown <= 0 ? 6.0f : 8.0f;
        int textWidth = textRenderer.getWidth(countdownText);

        context.getMatrices().push();
        context.getMatrices().translate(screenWidth / 2.0f, screenHeight / 2.0f - 50, 0);
        context.getMatrices().scale(scale, scale, 1.0f);
        context.getMatrices().translate(-textWidth / 2.0f, 0, 0);

        // Color based on countdown
        int color;
        if (countdown <= 0) {
            color = 0xFFFF0000; // Red for impact
        } else if (countdown <= 2) {
            color = 0xFFFF4400; // Orange
        } else if (countdown <= 3) {
            color = 0xFFFFAA00; // Yellow-orange
        } else {
            color = 0xFFFFFF00; // Yellow
        }

        // Draw shadow
        context.drawText(textRenderer, countdownText, 1, 1, 0xFF000000, false);
        // Draw main text
        context.drawText(textRenderer, countdownText, 0, 0, color, false);

        context.getMatrices().pop();

        // Draw "INCOMING MISSILE" warning
        if (countdown > 0) {
            String warningText = "⚠ INCOMING MISSILE ⚠";
            int warningWidth = textRenderer.getWidth(warningText);
            
            context.getMatrices().push();
            context.getMatrices().translate(screenWidth / 2.0f, screenHeight / 2.0f + 30, 0);
            context.getMatrices().scale(2.0f, 2.0f, 1.0f);
            context.getMatrices().translate(-warningWidth / 2.0f, 0, 0);
            
            // Flashing effect
            float flash = (float) Math.sin(System.currentTimeMillis() * 0.01) * 0.5f + 0.5f;
            int warningColor = 0xFF000000 | ((int)(255 * flash) << 16) | ((int)(100 * flash) << 8);
            
            context.drawText(textRenderer, warningText, 0, 0, warningColor, false);
            context.getMatrices().pop();
        }
    }
}
