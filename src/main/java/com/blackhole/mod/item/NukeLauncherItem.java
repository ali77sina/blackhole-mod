package com.blackhole.mod.item;

import com.blackhole.mod.BlackHoleMod;
import com.blackhole.mod.entity.MissileEntity;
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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

public class NukeLauncherItem extends Item {
    private static final int COOLDOWN_TICKS = 600; // 30 seconds cooldown
    private static final double MAX_RANGE = 100.0;
    public static final int COUNTDOWN_SECONDS = 5;

    public NukeLauncherItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack itemStack = user.getStackInHand(hand);

        // Raycast to find target
        Vec3d eyePos = user.getEyePos();
        Vec3d lookVec = user.getRotationVector();
        Vec3d endPos = eyePos.add(lookVec.multiply(MAX_RANGE));

        BlockHitResult hitResult = world.raycast(new RaycastContext(
                eyePos, endPos,
                RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,
                user
        ));

        if (hitResult.getType() == HitResult.Type.BLOCK) {
            Vec3d targetPos = hitResult.getPos();

            if (!world.isClient) {
                // Spawn the missile high above the target
                double spawnHeight = targetPos.y + 80; // 80 blocks above target
                
                MissileEntity missile = new MissileEntity(ModEntities.MISSILE, world);
                missile.setPosition(targetPos.x, spawnHeight, targetPos.z);
                missile.setTargetPos(targetPos);
                missile.setOwner(user);
                world.spawnEntity(missile);

                // Play launch sound
                world.playSound(null, user.getX(), user.getY(), user.getZ(),
                        SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundCategory.PLAYERS, 2.0F, 0.5F);

                // Add cooldown
                user.getItemCooldownManager().set(this, COOLDOWN_TICKS);
            }

            return TypedActionResult.success(itemStack, world.isClient());
        }

        return TypedActionResult.pass(itemStack);
    }

    @Override
    public boolean hasGlint(ItemStack stack) {
        return true;
    }
    
    // For the laser beam rendering - we need to know where player is aiming
    public static Vec3d getTargetPosition(PlayerEntity player, World world) {
        Vec3d eyePos = player.getEyePos();
        Vec3d lookVec = player.getRotationVector();
        Vec3d endPos = eyePos.add(lookVec.multiply(MAX_RANGE));

        BlockHitResult hitResult = world.raycast(new RaycastContext(
                eyePos, endPos,
                RaycastContext.ShapeType.OUTLINE,
                RaycastContext.FluidHandling.NONE,
                player
        ));

        if (hitResult.getType() == HitResult.Type.BLOCK) {
            return hitResult.getPos();
        }
        return endPos;
    }
}
