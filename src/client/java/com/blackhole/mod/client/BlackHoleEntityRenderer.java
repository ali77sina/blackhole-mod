package com.blackhole.mod.client;

import com.blackhole.mod.entity.BlackHoleEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

@Environment(EnvType.CLIENT)
public class BlackHoleEntityRenderer extends EntityRenderer<BlackHoleEntity> {
    private static final Identifier TEXTURE = Identifier.ofVanilla("textures/entity/end_portal.png");

    public BlackHoleEntityRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(BlackHoleEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light) {
        matrices.push();

        float size = entity.getCurrentSize();
        float age = entity.getAge() + tickDelta;

        // Rotate the black hole
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(age * 5));
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(age * 3));

        // Render multiple layers for depth effect
        renderBlackHoleCore(matrices, vertexConsumers, size, age);
        renderAccretionDisk(matrices, vertexConsumers, size, age);
        renderOuterGlow(matrices, vertexConsumers, size, age);

        matrices.pop();

        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    private void renderBlackHoleCore(MatrixStack matrices, VertexConsumerProvider vertexConsumers,
                                      float size, float age) {
        matrices.push();

        VertexConsumer consumer = vertexConsumers.getBuffer(RenderLayer.getEndGateway());
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        // Render a dark sphere-like shape using quads
        int segments = 16;
        float coreSize = size * 0.5f;

        for (int i = 0; i < segments; i++) {
            float angle1 = (float) (i * Math.PI * 2 / segments);
            float angle2 = (float) ((i + 1) * Math.PI * 2 / segments);

            for (int j = 0; j < segments / 2; j++) {
                float phi1 = (float) (j * Math.PI / (segments / 2));
                float phi2 = (float) ((j + 1) * Math.PI / (segments / 2));

                renderQuad(consumer, matrix,
                        spherePoint(angle1, phi1, coreSize),
                        spherePoint(angle2, phi1, coreSize),
                        spherePoint(angle2, phi2, coreSize),
                        spherePoint(angle1, phi2, coreSize),
                        0, 0, 0, 255);
            }
        }

        matrices.pop();
    }

    private void renderAccretionDisk(MatrixStack matrices, VertexConsumerProvider vertexConsumers,
                                      float size, float age) {
        matrices.push();
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90));

        VertexConsumer consumer = vertexConsumers.getBuffer(RenderLayer.getTranslucentMovingBlock());
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        int rings = 8;
        int segments = 32;

        for (int ring = 0; ring < rings; ring++) {
            float innerRadius = size * 0.6f + ring * size * 0.15f;
            float outerRadius = innerRadius + size * 0.15f;

            // Color gradient from purple to orange
            float t = ring / (float) rings;
            int r = (int) MathHelper.lerp(t, 128, 255);
            int g = (int) MathHelper.lerp(t, 0, 100);
            int b = (int) MathHelper.lerp(t, 255, 0);
            int a = (int) (200 * (1 - t * 0.5f));

            for (int i = 0; i < segments; i++) {
                float angle1 = (float) ((i + age * 0.1f * (rings - ring)) * Math.PI * 2 / segments);
                float angle2 = (float) ((i + 1 + age * 0.1f * (rings - ring)) * Math.PI * 2 / segments);

                float x1i = (float) (Math.cos(angle1) * innerRadius);
                float y1i = (float) (Math.sin(angle1) * innerRadius);
                float x2i = (float) (Math.cos(angle2) * innerRadius);
                float y2i = (float) (Math.sin(angle2) * innerRadius);
                float x1o = (float) (Math.cos(angle1) * outerRadius);
                float y1o = (float) (Math.sin(angle1) * outerRadius);
                float x2o = (float) (Math.cos(angle2) * outerRadius);
                float y2o = (float) (Math.sin(angle2) * outerRadius);

                consumer.vertex(matrix, x1i, y1i, 0).color(r, g, b, a).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 0, 1);
                consumer.vertex(matrix, x2i, y2i, 0).color(r, g, b, a).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 0, 1);
                consumer.vertex(matrix, x2o, y2o, 0).color(r, g, b, a).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 0, 1);
                consumer.vertex(matrix, x1o, y1o, 0).color(r, g, b, a).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 0, 1);
            }
        }

        matrices.pop();
    }

    private void renderOuterGlow(MatrixStack matrices, VertexConsumerProvider vertexConsumers,
                                  float size, float age) {
        matrices.push();

        VertexConsumer consumer = vertexConsumers.getBuffer(RenderLayer.getTranslucentMovingBlock());
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        // Pulsating glow effect
        float pulse = (float) (1 + 0.2 * Math.sin(age * 0.2));
        float glowSize = size * 2.0f * pulse;

        // Render glow billboards facing camera
        int glowLayers = 4;
        for (int layer = 0; layer < glowLayers; layer++) {
            float layerSize = glowSize * (1 - layer * 0.2f);
            int alpha = (int) (60 * (1 - layer / (float) glowLayers));

            consumer.vertex(matrix, -layerSize, -layerSize, 0).color(80, 0, 120, alpha).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 0, 1);
            consumer.vertex(matrix, layerSize, -layerSize, 0).color(80, 0, 120, alpha).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 0, 1);
            consumer.vertex(matrix, layerSize, layerSize, 0).color(80, 0, 120, alpha).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 0, 1);
            consumer.vertex(matrix, -layerSize, layerSize, 0).color(80, 0, 120, alpha).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 0, 1);
        }

        matrices.pop();
    }

    private float[] spherePoint(float theta, float phi, float radius) {
        return new float[]{
                (float) (radius * Math.sin(phi) * Math.cos(theta)),
                (float) (radius * Math.cos(phi)),
                (float) (radius * Math.sin(phi) * Math.sin(theta))
        };
    }

    private void renderQuad(VertexConsumer consumer, Matrix4f matrix,
                            float[] p1, float[] p2, float[] p3, float[] p4,
                            int r, int g, int b, int a) {
        consumer.vertex(matrix, p1[0], p1[1], p1[2]).color(r, g, b, a).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 1, 0);
        consumer.vertex(matrix, p2[0], p2[1], p2[2]).color(r, g, b, a).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 1, 0);
        consumer.vertex(matrix, p3[0], p3[1], p3[2]).color(r, g, b, a).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 1, 0);
        consumer.vertex(matrix, p4[0], p4[1], p4[2]).color(r, g, b, a).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(15728880).normal(0, 1, 0);
    }

    @Override
    public Identifier getTexture(BlackHoleEntity entity) {
        return TEXTURE;
    }
}
