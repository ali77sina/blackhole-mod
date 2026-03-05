package com.blackhole.mod.client;

import com.blackhole.mod.entity.MissileEntity;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix4f;

@Environment(EnvType.CLIENT)
public class MissileEntityRenderer extends EntityRenderer<MissileEntity> {

    public MissileEntityRenderer(EntityRendererFactory.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(MissileEntity entity, float yaw, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light) {
        matrices.push();

        // Rotate missile to point downward
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(180));
        
        // Slight wobble for realism
        float wobble = (float) Math.sin(entity.getAge() * 0.3) * 2;
        matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(wobble));

        VertexConsumer consumer = vertexConsumers.getBuffer(RenderLayer.getEntitySolid(getTexture(entity)));
        Matrix4f matrix = matrices.peek().getPositionMatrix();

        // Missile body (cylinder-ish shape made of quads)
        float bodyRadius = 0.15f;
        float bodyLength = 1.5f;
        int segments = 8;

        // Main body - dark gray metal
        for (int i = 0; i < segments; i++) {
            float angle1 = (float) (i * Math.PI * 2 / segments);
            float angle2 = (float) ((i + 1) * Math.PI * 2 / segments);

            float x1 = (float) Math.cos(angle1) * bodyRadius;
            float z1 = (float) Math.sin(angle1) * bodyRadius;
            float x2 = (float) Math.cos(angle2) * bodyRadius;
            float z2 = (float) Math.sin(angle2) * bodyRadius;

            // Body panel
            renderQuad(consumer, matrix,
                    x1, 0, z1,
                    x2, 0, z2,
                    x2, bodyLength, z2,
                    x1, bodyLength, z1,
                    80, 80, 90, 255, light);
        }

        // Nose cone - red tip
        float noseLength = 0.5f;
        for (int i = 0; i < segments; i++) {
            float angle1 = (float) (i * Math.PI * 2 / segments);
            float angle2 = (float) ((i + 1) * Math.PI * 2 / segments);

            float x1 = (float) Math.cos(angle1) * bodyRadius;
            float z1 = (float) Math.sin(angle1) * bodyRadius;
            float x2 = (float) Math.cos(angle2) * bodyRadius;
            float z2 = (float) Math.sin(angle2) * bodyRadius;

            // Nose cone triangle
            renderTriangle(consumer, matrix,
                    0, -noseLength, 0,
                    x1, 0, z1,
                    x2, 0, z2,
                    200, 50, 50, 255, light);
        }

        // Fins - 4 fins at the back
        float finSize = 0.3f;
        float finThickness = 0.02f;
        for (int i = 0; i < 4; i++) {
            matrices.push();
            matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i * 90));
            
            Matrix4f finMatrix = matrices.peek().getPositionMatrix();
            
            // Fin (triangle shape)
            renderQuad(consumer, finMatrix,
                    bodyRadius, bodyLength - 0.3f, -finThickness,
                    bodyRadius + finSize, bodyLength, -finThickness,
                    bodyRadius + finSize, bodyLength, finThickness,
                    bodyRadius, bodyLength - 0.3f, finThickness,
                    60, 60, 70, 255, light);
            
            // Fin back
            renderQuad(consumer, finMatrix,
                    bodyRadius, bodyLength, -finThickness,
                    bodyRadius + finSize, bodyLength, -finThickness,
                    bodyRadius + finSize, bodyLength, finThickness,
                    bodyRadius, bodyLength, finThickness,
                    60, 60, 70, 255, light);
            
            matrices.pop();
        }

        // Warning stripes on body
        float stripeY = bodyLength * 0.3f;
        for (int i = 0; i < segments; i++) {
            float angle1 = (float) (i * Math.PI * 2 / segments);
            float angle2 = (float) ((i + 1) * Math.PI * 2 / segments);

            float x1 = (float) Math.cos(angle1) * (bodyRadius + 0.001f);
            float z1 = (float) Math.sin(angle1) * (bodyRadius + 0.001f);
            float x2 = (float) Math.cos(angle2) * (bodyRadius + 0.001f);
            float z2 = (float) Math.sin(angle2) * (bodyRadius + 0.001f);

            // Yellow stripe
            int color = (i % 2 == 0) ? 220 : 50;
            renderQuad(consumer, matrix,
                    x1, stripeY, z1,
                    x2, stripeY, z2,
                    x2, stripeY + 0.15f, z2,
                    x1, stripeY + 0.15f, z1,
                    color, color, 0, 255, light);
        }

        // Engine nozzle at back
        float nozzleRadius = bodyRadius * 0.8f;
        for (int i = 0; i < segments; i++) {
            float angle1 = (float) (i * Math.PI * 2 / segments);
            float angle2 = (float) ((i + 1) * Math.PI * 2 / segments);

            float x1 = (float) Math.cos(angle1) * nozzleRadius;
            float z1 = (float) Math.sin(angle1) * nozzleRadius;
            float x2 = (float) Math.cos(angle2) * nozzleRadius;
            float z2 = (float) Math.sin(angle2) * nozzleRadius;

            renderQuad(consumer, matrix,
                    x1, bodyLength, z1,
                    x2, bodyLength, z2,
                    x2, bodyLength + 0.2f, z2,
                    x1, bodyLength + 0.2f, z1,
                    40, 40, 45, 255, light);
        }

        matrices.pop();

        super.render(entity, yaw, tickDelta, matrices, vertexConsumers, light);
    }

    private void renderQuad(VertexConsumer consumer, Matrix4f matrix,
                            float x1, float y1, float z1,
                            float x2, float y2, float z2,
                            float x3, float y3, float z3,
                            float x4, float y4, float z4,
                            int r, int g, int b, int a, int light) {
        consumer.vertex(matrix, x1, y1, z1).color(r, g, b, a).texture(0, 0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0, 0, 1);
        consumer.vertex(matrix, x2, y2, z2).color(r, g, b, a).texture(1, 0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0, 0, 1);
        consumer.vertex(matrix, x3, y3, z3).color(r, g, b, a).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0, 0, 1);
        consumer.vertex(matrix, x4, y4, z4).color(r, g, b, a).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0, 0, 1);
    }

    private void renderTriangle(VertexConsumer consumer, Matrix4f matrix,
                                float x1, float y1, float z1,
                                float x2, float y2, float z2,
                                float x3, float y3, float z3,
                                int r, int g, int b, int a, int light) {
        consumer.vertex(matrix, x1, y1, z1).color(r, g, b, a).texture(0.5f, 0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0, -1, 0);
        consumer.vertex(matrix, x2, y2, z2).color(r, g, b, a).texture(0, 1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0, -1, 0);
        consumer.vertex(matrix, x3, y3, z3).color(r, g, b, a).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0, -1, 0);
        consumer.vertex(matrix, x3, y3, z3).color(r, g, b, a).texture(1, 1).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(0, -1, 0);
    }

    @Override
    public Identifier getTexture(MissileEntity entity) {
        return Identifier.ofVanilla("textures/block/iron_block.png");
    }
}
