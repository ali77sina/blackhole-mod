package com.blackhole.mod.item;

import com.blackhole.mod.BlackHoleMod;
import com.blackhole.mod.entity.BlackHoleEntity;
import com.blackhole.mod.entity.ModEntities;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

public class BlackHoleWandItem extends Item {
    private static final int COOLDOWN_TICKS = 200; // 10 seconds cooldown
    private static final double MAX_CAST_DISTANCE = 50.0; // Can cast up to 50 blocks away

    public BlackHoleWandItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack itemStack = user.getStackInHand(hand);

        if (!world.isClient) {
            // Raycast to find where the player is looking (up to MAX_CAST_DISTANCE blocks)
            Vec3d eyePos = user.getEyePos();
            Vec3d lookVec = user.getRotationVector();
            Vec3d endPos = eyePos.add(lookVec.multiply(MAX_CAST_DISTANCE));
            
            BlockHitResult hitResult = world.raycast(new RaycastContext(
                    eyePos, endPos,
                    RaycastContext.ShapeType.OUTLINE,
                    RaycastContext.FluidHandling.NONE,
                    user
            ));
            
            Vec3d spawnPos;
            if (hitResult.getType() == HitResult.Type.BLOCK) {
                // Hit a block - spawn slightly in front of it
                spawnPos = hitResult.getPos().add(lookVec.multiply(-1.5));
            } else {
                // Didn't hit anything - spawn at max distance
                spawnPos = endPos;
            }

            // Spawn the black hole entity
            BlackHoleEntity blackHole = new BlackHoleEntity(ModEntities.BLACK_HOLE, world);
            blackHole.setPosition(spawnPos.x, spawnPos.y, spawnPos.z);
            blackHole.setOwner(user); // Set owner so they're immune
            world.spawnEntity(blackHole);

            // Play a dramatic sound
            world.playSound(null, user.getX(), user.getY(), user.getZ(),
                    SoundEvents.ENTITY_WITHER_SPAWN, SoundCategory.PLAYERS, 1.0F, 0.5F);
            
            // Also play sound at spawn location
            world.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                    SoundEvents.BLOCK_END_PORTAL_SPAWN, SoundCategory.HOSTILE, 2.0F, 0.5F);

            // Add cooldown
            user.getItemCooldownManager().set(this, COOLDOWN_TICKS);
        }

        return TypedActionResult.success(itemStack, world.isClient());
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        return true; // Makes the item have an enchanted glint
    }
}
