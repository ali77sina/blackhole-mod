package com.blackhole.mod.entity;

import com.blackhole.mod.BlackHoleMod;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.UUID;

public class MissileEntity extends Entity {
    private static final TrackedData<Integer> COUNTDOWN = DataTracker.registerData(MissileEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Float> TARGET_X = DataTracker.registerData(MissileEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> TARGET_Y = DataTracker.registerData(MissileEntity.class, TrackedDataHandlerRegistry.FLOAT);
    private static final TrackedData<Float> TARGET_Z = DataTracker.registerData(MissileEntity.class, TrackedDataHandlerRegistry.FLOAT);
    
    private static final int EXPLOSION_RADIUS = 25;
    private static final int MUSHROOM_HEIGHT = 40;
    
    private int age = 0;
    private UUID ownerUUID = null;
    private int lastCountdown = 5;

    public MissileEntity(EntityType<?> type, World world) {
        super(type, world);
        this.noClip = false;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        builder.add(COUNTDOWN, 5);
        builder.add(TARGET_X, 0.0F);
        builder.add(TARGET_Y, 0.0F);
        builder.add(TARGET_Z, 0.0F);
    }

    public void setTargetPos(Vec3d pos) {
        this.dataTracker.set(TARGET_X, (float) pos.x);
        this.dataTracker.set(TARGET_Y, (float) pos.y);
        this.dataTracker.set(TARGET_Z, (float) pos.z);
    }

    public Vec3d getTargetPos() {
        return new Vec3d(
                this.dataTracker.get(TARGET_X),
                this.dataTracker.get(TARGET_Y),
                this.dataTracker.get(TARGET_Z)
        );
    }

    public int getCountdown() {
        return this.dataTracker.get(COUNTDOWN);
    }

    public void setOwner(PlayerEntity player) {
        this.ownerUUID = player.getUuid();
    }

    public boolean isOwner(Entity entity) {
        if (ownerUUID == null) return false;
        return entity.getUuid().equals(ownerUUID);
    }

    @Override
    public void tick() {
        super.tick();
        age++;

        Vec3d target = getTargetPos();
        double distanceToTarget = this.getPos().distanceTo(target);

        if (!this.getWorld().isClient) {
            // Calculate descent speed based on distance
            double speed = Math.min(2.0, distanceToTarget / 20.0 + 0.5);
            
            // Move towards target
            Vec3d direction = target.subtract(this.getPos()).normalize();
            this.setVelocity(direction.multiply(speed));
            
            // Update countdown based on distance/time
            int newCountdown = Math.max(0, (int) Math.ceil(distanceToTarget / 16.0));
            newCountdown = Math.min(5, newCountdown);
            
            if (newCountdown != lastCountdown) {
                this.dataTracker.set(COUNTDOWN, newCountdown);
                lastCountdown = newCountdown;
                
                // Play countdown sound
                if (newCountdown > 0) {
                    this.getWorld().playSound(null, target.x, target.y, target.z,
                            SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), SoundCategory.HOSTILE, 3.0F, 1.0F + (5 - newCountdown) * 0.1F);
                }
            }

            // Spawn smoke trail
            if (this.getWorld() instanceof ServerWorld serverWorld) {
                // Main smoke trail
                serverWorld.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        this.getX(), this.getY() + 1.5, this.getZ(),
                        3, 0.1, 0.1, 0.1, 0.02);
                
                // Fire from engine
                serverWorld.spawnParticles(ParticleTypes.FLAME,
                        this.getX(), this.getY() + 2.0, this.getZ(),
                        5, 0.05, 0.2, 0.05, 0.02);
                
                // Sparks
                if (age % 2 == 0) {
                    serverWorld.spawnParticles(ParticleTypes.LAVA,
                            this.getX(), this.getY() + 1.8, this.getZ(),
                            1, 0.1, 0.1, 0.1, 0.0);
                }
            }

            // Play falling sound
            if (age % 10 == 0) {
                this.getWorld().playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.ENTITY_FIREWORK_ROCKET_LAUNCH, SoundCategory.HOSTILE, 2.0F, 0.3F);
            }

            // Check for impact
            if (distanceToTarget < 3.0 || this.isOnGround() || age > 200) {
                explode();
                this.discard();
            }
        }

        // Move the entity
        this.move(net.minecraft.entity.MovementType.SELF, this.getVelocity());
    }

    private void explode() {
        if (!(this.getWorld() instanceof ServerWorld serverWorld)) return;

        Vec3d explosionCenter = this.getPos();

        // MASSIVE EXPLOSION SOUNDS
        serverWorld.playSound(null, explosionCenter.x, explosionCenter.y, explosionCenter.z,
                SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, 10.0F, 0.3F);
        serverWorld.playSound(null, explosionCenter.x, explosionCenter.y, explosionCenter.z,
                SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 10.0F, 0.5F);
        serverWorld.playSound(null, explosionCenter.x, explosionCenter.y, explosionCenter.z,
                SoundEvents.ENTITY_WITHER_DEATH, SoundCategory.HOSTILE, 5.0F, 0.5F);

        BlockPos center = this.getBlockPos();

        // Create crater
        for (int x = -EXPLOSION_RADIUS; x <= EXPLOSION_RADIUS; x++) {
            for (int y = -EXPLOSION_RADIUS / 2; y <= EXPLOSION_RADIUS / 3; y++) {
                for (int z = -EXPLOSION_RADIUS; z <= EXPLOSION_RADIUS; z++) {
                    double distance = Math.sqrt(x * x + y * y * 4 + z * z); // Flattened sphere for crater

                    if (distance <= EXPLOSION_RADIUS) {
                        BlockPos pos = center.add(x, y, z);
                        BlockState state = serverWorld.getBlockState(pos);

                        if (state.getBlock() != Blocks.BEDROCK && state.getHardness(serverWorld, pos) >= 0) {
                            if (distance <= EXPLOSION_RADIUS * 0.7) {
                                serverWorld.setBlockState(pos, Blocks.AIR.getDefaultState());
                            } else if (serverWorld.random.nextDouble() < 0.7) {
                                serverWorld.setBlockState(pos, Blocks.AIR.getDefaultState());
                            }
                        }
                    }
                }
            }
        }

        // MUSHROOM CLOUD EFFECT
        spawnMushroomCloud(serverWorld, explosionCenter);

        // Damage and knockback entities
        Box damageBox = new Box(
                explosionCenter.x - EXPLOSION_RADIUS * 2, explosionCenter.y - EXPLOSION_RADIUS, explosionCenter.z - EXPLOSION_RADIUS * 2,
                explosionCenter.x + EXPLOSION_RADIUS * 2, explosionCenter.y + EXPLOSION_RADIUS * 2, explosionCenter.z + EXPLOSION_RADIUS * 2
        );

        for (Entity entity : serverWorld.getOtherEntities(this, damageBox)) {
            if (entity instanceof LivingEntity living) {
                boolean isOwnerEntity = isOwner(entity);
                
                Vec3d direction = entity.getPos().subtract(explosionCenter).normalize();
                double distance = entity.getPos().distanceTo(explosionCenter);
                double knockbackStrength = Math.max(0, (EXPLOSION_RADIUS * 2 - distance) / EXPLOSION_RADIUS) * 5.0;

                if (isOwnerEntity) {
                    knockbackStrength *= 0.2;
                }

                living.setVelocity(direction.multiply(knockbackStrength).add(0, 2.0, 0));
                living.velocityModified = true;

                float damage = (float) (50.0 * (1.0 - distance / (EXPLOSION_RADIUS * 2)));
                if (isOwnerEntity) {
                    damage *= 0.1;
                }
                if (damage > 0) {
                    living.damage(serverWorld.getDamageSources().magic(), damage);
                }
            }
        }
    }

    private void spawnMushroomCloud(ServerWorld world, Vec3d center) {
        // Initial flash
        world.spawnParticles(ParticleTypes.FLASH,
                center.x, center.y, center.z,
                20, 1.0, 1.0, 1.0, 0.0);

        // Ground explosion ring
        for (int i = 0; i < 50; i++) {
            double angle = i * Math.PI * 2 / 50;
            for (double dist = 2; dist < EXPLOSION_RADIUS; dist += 2) {
                world.spawnParticles(ParticleTypes.EXPLOSION,
                        center.x + Math.cos(angle) * dist,
                        center.y,
                        center.z + Math.sin(angle) * dist,
                        1, 0, 0, 0, 0);
            }
        }

        // Mushroom stem (rising column of smoke/fire)
        for (int y = 0; y < MUSHROOM_HEIGHT; y += 2) {
            double stemRadius = 3.0 + (y / (double) MUSHROOM_HEIGHT) * 5.0;
            int particles = 10 + y / 2;
            
            for (int i = 0; i < particles; i++) {
                double angle = i * Math.PI * 2 / particles;
                world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        center.x + Math.cos(angle) * stemRadius,
                        center.y + y,
                        center.z + Math.sin(angle) * stemRadius,
                        1, 0.5, 1.0, 0.5, 0.1);
                
                if (y < MUSHROOM_HEIGHT / 2) {
                    world.spawnParticles(ParticleTypes.FLAME,
                            center.x + Math.cos(angle) * stemRadius * 0.5,
                            center.y + y,
                            center.z + Math.sin(angle) * stemRadius * 0.5,
                            1, 0.3, 0.5, 0.3, 0.05);
                }
            }
        }

        // Mushroom cap (expanding dome at top)
        double capY = center.y + MUSHROOM_HEIGHT;
        for (int layer = 0; layer < 5; layer++) {
            double layerY = capY - layer * 2;
            double capRadius = 8.0 + layer * 4.0;
            int capParticles = 30 + layer * 10;
            
            for (int i = 0; i < capParticles; i++) {
                double angle = i * Math.PI * 2 / capParticles;
                world.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        center.x + Math.cos(angle) * capRadius,
                        layerY,
                        center.z + Math.sin(angle) * capRadius,
                        2, 1.0, 0.5, 1.0, 0.05);
            }
            
            // Inner glow
            if (layer < 3) {
                for (int i = 0; i < capParticles / 2; i++) {
                    double angle = i * Math.PI * 2 / (capParticles / 2);
                    world.spawnParticles(ParticleTypes.FLAME,
                            center.x + Math.cos(angle) * capRadius * 0.6,
                            layerY,
                            center.z + Math.sin(angle) * capRadius * 0.6,
                            1, 0.5, 0.3, 0.5, 0.02);
                }
            }
        }

        // Top of mushroom cap
        world.spawnParticles(ParticleTypes.EXPLOSION_EMITTER,
                center.x, capY + 5, center.z,
                5, 3.0, 2.0, 3.0, 0.0);

        // Shockwave ring on ground
        for (int ring = 0; ring < 5; ring++) {
            double ringRadius = EXPLOSION_RADIUS + ring * 5;
            for (int i = 0; i < 40; i++) {
                double angle = i * Math.PI * 2 / 40;
                world.spawnParticles(ParticleTypes.CLOUD,
                        center.x + Math.cos(angle) * ringRadius,
                        center.y + 1,
                        center.z + Math.sin(angle) * ringRadius,
                        1, 0.5, 0.2, 0.5, 0.1);
            }
        }

        // Debris flying outward
        for (int i = 0; i < 100; i++) {
            double angle = world.random.nextDouble() * Math.PI * 2;
            double speed = 0.5 + world.random.nextDouble() * 2.0;
            double upSpeed = 0.3 + world.random.nextDouble() * 1.0;
            
            world.spawnParticles(ParticleTypes.LARGE_SMOKE,
                    center.x, center.y + 2, center.z,
                    1,
                    Math.cos(angle) * speed,
                    upSpeed,
                    Math.sin(angle) * speed,
                    0.1);
        }

        // Fire particles at ground level
        for (int i = 0; i < 200; i++) {
            double angle = world.random.nextDouble() * Math.PI * 2;
            double dist = world.random.nextDouble() * EXPLOSION_RADIUS;
            world.spawnParticles(ParticleTypes.FLAME,
                    center.x + Math.cos(angle) * dist,
                    center.y + world.random.nextDouble() * 3,
                    center.z + Math.sin(angle) * dist,
                    1, 0.2, 0.2, 0.2, 0.05);
        }

        // Soul fire for eerie effect
        world.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME,
                center.x, center.y + MUSHROOM_HEIGHT / 2, center.z,
                50, 5.0, 10.0, 5.0, 0.1);
    }

    public int getAge() {
        return this.age;
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        this.age = nbt.getInt("Age");
        if (nbt.contains("TargetX")) {
            setTargetPos(new Vec3d(nbt.getDouble("TargetX"), nbt.getDouble("TargetY"), nbt.getDouble("TargetZ")));
        }
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.putInt("Age", this.age);
        Vec3d target = getTargetPos();
        nbt.putDouble("TargetX", target.x);
        nbt.putDouble("TargetY", target.y);
        nbt.putDouble("TargetZ", target.z);
    }
}
