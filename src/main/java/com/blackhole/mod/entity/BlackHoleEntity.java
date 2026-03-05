package com.blackhole.mod.entity;

import com.blackhole.mod.BlackHoleMod;
import com.blackhole.mod.item.ModItems;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class BlackHoleEntity extends Entity {
    private static final int LIFETIME_TICKS = 140; // 7 seconds total (5 sec suction + 2 sec collapse)
    private static final int COLLAPSE_START_TICK = 100; // Start collapsing at 5 seconds
    private static final double SUCTION_RADIUS = 20.0;
    private static final double KILL_RADIUS = 1.5;
    private static final double SUCTION_STRENGTH = 0.18;
    private static final int CRATER_RADIUS = 16;

    private int age = 0;
    private float currentSize = 0.5F;
    private final List<BlockPos> absorbedBlocks = new ArrayList<>();
    private final List<OrbitingBlock> orbitingBlocks = new ArrayList<>();
    private UUID ownerUUID = null;

    public static class OrbitingBlock {
        public BlockState state;
        public double angle;
        public double height;
        public double radius;
        public double orbitSpeed;
        
        public OrbitingBlock(BlockState state, double angle, double height, double radius) {
            this.state = state;
            this.angle = angle;
            this.height = height;
            this.radius = radius;
            this.orbitSpeed = 0.1 + Math.random() * 0.15;
        }
    }

    public BlackHoleEntity(EntityType<?> type, World world) {
        super(type, world);
        this.noClip = true;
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

        if (!this.getWorld().isClient) {
            // Size changes based on phase
            if (age < COLLAPSE_START_TICK) {
                // Growing phase
                currentSize = 0.5F + (age / (float) COLLAPSE_START_TICK) * 3.0F;
            } else {
                // Collapse phase - shrink dramatically
                float collapseProgress = (age - COLLAPSE_START_TICK) / (float) (LIFETIME_TICKS - COLLAPSE_START_TICK);
                currentSize = 3.5F * (1.0F - collapseProgress * collapseProgress); // Quadratic shrink for dramatic effect
                
                // Play intense sound during collapse
                if (age % 5 == 0) {
                    this.getWorld().playSound(null, this.getX(), this.getY(), this.getZ(),
                            SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.HOSTILE, 2.0F, 0.3F + collapseProgress);
                }
            }

            // Apply suction to entities
            applyEntitySuction();

            // Pull out and orbit blocks (main phase only)
            if (age > 20 && age < COLLAPSE_START_TICK) {
                pullOutBlocks();
            }
            
            // Update orbiting blocks
            updateOrbitingBlocks();

            // Play ambient sounds
            if (age % 10 == 0 && age < COLLAPSE_START_TICK) {
                this.getWorld().playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.BLOCK_PORTAL_AMBIENT, SoundCategory.HOSTILE, 2.0F, 0.1F);
            }

            // Explode after lifetime
            if (age >= LIFETIME_TICKS) {
                explodeAndCreateCrater();
                this.discard();
            }
        } else {
            // Client-side particle effects
            spawnParticles();
        }
    }

    private void applyEntitySuction() {
        Box suctionBox = new Box(
                this.getX() - SUCTION_RADIUS, this.getY() - SUCTION_RADIUS, this.getZ() - SUCTION_RADIUS,
                this.getX() + SUCTION_RADIUS, this.getY() + SUCTION_RADIUS, this.getZ() + SUCTION_RADIUS
        );

        List<Entity> entities = this.getWorld().getOtherEntities(this, suctionBox);

        for (Entity entity : entities) {
            if (entity instanceof BlackHoleEntity) continue;
            
            // Skip the owner (caster) - they're immune
            if (isOwner(entity)) continue;

            double distance = entity.getPos().distanceTo(this.getPos());

            // Kill entities that get too close (but not the owner)
            if (distance < KILL_RADIUS) {
                if (entity instanceof LivingEntity living) {
                    living.damage(this.getWorld().getDamageSources().magic(), 1000.0F);
                } else if (entity instanceof ItemEntity) {
                    entity.discard();
                }
                continue;
            }

            // Apply suction force (stronger when closer)
            if (distance < SUCTION_RADIUS && distance > 0) {
                Vec3d direction = this.getPos().subtract(entity.getPos()).normalize();
                double strength = SUCTION_STRENGTH * (1.0 - (distance / SUCTION_RADIUS)) * (currentSize / 3.0F);

                // Players get less suction
                if (entity instanceof PlayerEntity) {
                    strength *= 0.4;
                }
                
                // During collapse, suction gets much stronger
                if (age >= COLLAPSE_START_TICK) {
                    strength *= 2.0;
                }

                Vec3d velocity = entity.getVelocity().add(direction.multiply(strength));
                entity.setVelocity(velocity);
                entity.velocityModified = true;

                // Damage entities being pulled in
                if (entity instanceof LivingEntity living && age % 20 == 0) {
                    living.damage(this.getWorld().getDamageSources().magic(), 2.0F);
                }
            }
        }
        
        // Control FallingBlockEntities - make them orbit properly in a vortex
        Box orbitBox = new Box(
                this.getX() - SUCTION_RADIUS * 2, this.getY() - SUCTION_RADIUS * 2, this.getZ() - SUCTION_RADIUS * 2,
                this.getX() + SUCTION_RADIUS * 2, this.getY() + SUCTION_RADIUS * 2, this.getZ() + SUCTION_RADIUS * 2
        );
        
        for (Entity entity : this.getWorld().getOtherEntities(this, orbitBox)) {
            if (entity instanceof FallingBlockEntity fallingBlock) {
                double distance = entity.getPos().distanceTo(this.getPos());
                
                // Destroy blocks that get too close to center
                if (distance < KILL_RADIUS + 0.5) {
                    if (this.getWorld() instanceof ServerWorld sw) {
                        sw.spawnParticles(ParticleTypes.SMOKE, entity.getX(), entity.getY(), entity.getZ(), 5, 0.2, 0.2, 0.2, 0.02);
                    }
                    entity.discard();
                    continue;
                }
                
                // Calculate proper orbital velocity
                Vec3d relativePos = entity.getPos().subtract(this.getPos());
                double horizontalDist = Math.sqrt(relativePos.x * relativePos.x + relativePos.z * relativePos.z);
                
                // Tangential velocity (perpendicular to radius, creates orbit)
                double orbitSpeed = 0.35 + (0.15 * (1.0 - Math.min(1.0, distance / 10.0))); // Faster when closer
                Vec3d tangent = new Vec3d(-relativePos.z, 0, relativePos.x).normalize();
                
                // Inward pull (keeps them from flying away)
                double targetRadius = 4.0 + (distance * 0.3); // Desired orbit radius
                double pullStrength = 0.08 * (horizontalDist - targetRadius) / targetRadius;
                pullStrength = Math.max(-0.15, Math.min(0.15, pullStrength)); // Clamp
                
                // Vertical centering (pulls toward black hole's Y level)
                double verticalPull = -relativePos.y * 0.05;
                
                // During collapse, pull everything inward faster
                if (age >= COLLAPSE_START_TICK) {
                    float collapseProgress = (age - COLLAPSE_START_TICK) / (float) (LIFETIME_TICKS - COLLAPSE_START_TICK);
                    pullStrength += 0.1 + collapseProgress * 0.3;
                    orbitSpeed *= 1.5 + collapseProgress;
                }
                
                // Apply the orbital velocity
                Vec3d inwardPull = relativePos.normalize().multiply(-pullStrength);
                Vec3d newVelocity = tangent.multiply(orbitSpeed)
                        .add(inwardPull)
                        .add(0, verticalPull, 0);
                
                // Smooth transition to new velocity (don't jerk suddenly)
                Vec3d currentVel = entity.getVelocity();
                Vec3d smoothedVel = currentVel.multiply(0.7).add(newVelocity.multiply(0.3));
                
                fallingBlock.setVelocity(smoothedVel);
                fallingBlock.velocityModified = true;
                fallingBlock.setNoGravity(true);
                fallingBlock.timeFalling = 1; // Prevent it from placing itself
            }
        }
    }

    private void pullOutBlocks() {
        if (!(this.getWorld() instanceof ServerWorld serverWorld)) return;

        // Count current orbiting blocks
        Box countBox = new Box(
                this.getX() - SUCTION_RADIUS * 2, this.getY() - SUCTION_RADIUS * 2, this.getZ() - SUCTION_RADIUS * 2,
                this.getX() + SUCTION_RADIUS * 2, this.getY() + SUCTION_RADIUS * 2, this.getZ() + SUCTION_RADIUS * 2
        );
        int currentOrbitingBlocks = 0;
        for (Entity e : serverWorld.getOtherEntities(this, countBox)) {
            if (e instanceof FallingBlockEntity) currentOrbitingBlocks++;
        }
        
        // Limit max orbiting blocks for performance and visuals
        int maxOrbitingBlocks = 80;
        if (currentOrbitingBlocks >= maxOrbitingBlocks) return;

        double pullRadius = Math.min(SUCTION_RADIUS * 0.9, (age - 20) / 6.0 + 5.0);
        BlockPos center = this.getBlockPos();

        int blocksPulledThisTick = 0;
        int maxBlocksPerTick = 4 + (age / 25);

        for (int attempt = 0; attempt < 80 && blocksPulledThisTick < maxBlocksPerTick; attempt++) {
            // Random position within radius - prefer blocks at medium distance
            double angle = serverWorld.random.nextDouble() * Math.PI * 2;
            double dist = 4.0 + serverWorld.random.nextDouble() * (pullRadius - 4.0);
            double yOff = (serverWorld.random.nextDouble() - 0.5) * pullRadius * 0.8;
            
            int x = (int) (Math.cos(angle) * dist);
            int y = (int) yOff;
            int z = (int) (Math.sin(angle) * dist);
            
            BlockPos pos = center.add(x, y, z);
            BlockState state = serverWorld.getBlockState(pos);

            if (!state.isAir() && state.getHardness(serverWorld, pos) >= 0 &&
                    state.getBlock() != Blocks.BEDROCK && 
                    state.getBlock() != Blocks.OBSIDIAN &&
                    state.getBlock() != Blocks.END_PORTAL_FRAME &&
                    !absorbedBlocks.contains(pos)) {

                double distance = Math.sqrt(x * x + y * y + z * z);
                double chance = 0.5; // Higher base chance
                
                if (serverWorld.random.nextDouble() < chance) {
                    absorbedBlocks.add(pos);
                    
                    // Remove the block first
                    serverWorld.setBlockState(pos, Blocks.AIR.getDefaultState());
                    
                    // Create a falling block entity
                    FallingBlockEntity fallingBlock = FallingBlockEntity.spawnFromBlock(serverWorld, pos, state);
                    if (fallingBlock != null) {
                        fallingBlock.setNoGravity(true);
                        fallingBlock.dropItem = false;
                        fallingBlock.timeFalling = 1;
                        
                        // Give it initial tangential velocity to start orbiting immediately
                        Vec3d toCenter = this.getPos().subtract(Vec3d.ofCenter(pos));
                        Vec3d tangent = new Vec3d(-toCenter.z, 0, toCenter.x).normalize();
                        double initialSpeed = 0.4;
                        fallingBlock.setVelocity(tangent.multiply(initialSpeed));
                    }
                    
                    blocksPulledThisTick++;

                    // Spawn particles at pulled block location
                    serverWorld.spawnParticles(ParticleTypes.CLOUD,
                            pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            3, 0.2, 0.2, 0.2, 0.02);
                }
            }
        }
    }

    private void updateOrbitingBlocks() {
        // Handled in applyEntitySuction for proper physics each tick
    }

    private void spawnParticles() {
        World world = this.getWorld();
        
        boolean isCollapsing = age >= COLLAPSE_START_TICK;
        float collapseProgress = isCollapsing ? (age - COLLAPSE_START_TICK) / (float) (LIFETIME_TICKS - COLLAPSE_START_TICK) : 0;

        // Swirling particles being sucked in - more intense during collapse
        int particleCount = isCollapsing ? 40 : 25;
        for (int i = 0; i < particleCount; i++) {
            double angle = world.random.nextDouble() * Math.PI * 2;
            double radius = world.random.nextDouble() * SUCTION_RADIUS * (isCollapsing ? 0.5 : 0.8);
            double height = (world.random.nextDouble() - 0.5) * SUCTION_RADIUS * (isCollapsing ? 0.3 : 1.0);

            double px = this.getX() + Math.cos(angle) * radius;
            double py = this.getY() + height;
            double pz = this.getZ() + Math.sin(angle) * radius;

            // Velocity towards center with spiral - faster during collapse
            Vec3d toCenter = new Vec3d(this.getX() - px, this.getY() - py, this.getZ() - pz).normalize();
            double spiralAngle = angle + Math.PI / 2;
            double spiralStrength = isCollapsing ? 0.05 : 0.1;
            Vec3d spiral = new Vec3d(Math.cos(spiralAngle), 0, Math.sin(spiralAngle)).multiply(spiralStrength);
            double pullSpeed = isCollapsing ? 0.4 + collapseProgress * 0.3 : 0.2;
            Vec3d velocity = toCenter.multiply(pullSpeed).add(spiral);

            world.addParticle(ParticleTypes.PORTAL,
                    px, py, pz,
                    velocity.x, velocity.y, velocity.z);
        }

        // Core particles (dark and ominous)
        int coreParticles = isCollapsing ? 20 : 10;
        for (int i = 0; i < coreParticles; i++) {
            double ox = (world.random.nextDouble() - 0.5) * currentSize;
            double oy = (world.random.nextDouble() - 0.5) * currentSize;
            double oz = (world.random.nextDouble() - 0.5) * currentSize;

            world.addParticle(ParticleTypes.SQUID_INK,
                    this.getX() + ox, this.getY() + oy, this.getZ() + oz,
                    0, 0, 0);
        }

        // Smoke ring - expands during collapse
        for (int i = 0; i < 8; i++) {
            double angle = world.random.nextDouble() * Math.PI * 2;
            double radius = currentSize * 1.5;

            world.addParticle(ParticleTypes.LARGE_SMOKE,
                    this.getX() + Math.cos(angle) * radius,
                    this.getY(),
                    this.getZ() + Math.sin(angle) * radius,
                    0, 0.02, 0);
        }

        // Dragon breath for extra effect
        if (age % 3 == 0) {
            for (int i = 0; i < 3; i++) {
                world.addParticle(ParticleTypes.DRAGON_BREATH,
                        this.getX(), this.getY(), this.getZ(),
                        (world.random.nextDouble() - 0.5) * 0.5,
                        (world.random.nextDouble() - 0.5) * 0.5,
                        (world.random.nextDouble() - 0.5) * 0.5);
            }
        }
        
        // During collapse - add electric/energy particles
        if (isCollapsing) {
            for (int i = 0; i < 15; i++) {
                double angle = world.random.nextDouble() * Math.PI * 2;
                double dist = currentSize * 2 + world.random.nextDouble() * 3;
                world.addParticle(ParticleTypes.ELECTRIC_SPARK,
                        this.getX() + Math.cos(angle) * dist,
                        this.getY() + (world.random.nextDouble() - 0.5) * 4,
                        this.getZ() + Math.sin(angle) * dist,
                        -Math.cos(angle) * 0.3, 0, -Math.sin(angle) * 0.3);
            }
            
            // Reverse explosion particles (imploding effect)
            if (age % 2 == 0) {
                for (int i = 0; i < 5; i++) {
                    double angle = world.random.nextDouble() * Math.PI * 2;
                    double phi = world.random.nextDouble() * Math.PI;
                    double dist = 5 + world.random.nextDouble() * 5;
                    double px = this.getX() + Math.sin(phi) * Math.cos(angle) * dist;
                    double py = this.getY() + Math.cos(phi) * dist;
                    double pz = this.getZ() + Math.sin(phi) * Math.sin(angle) * dist;
                    
                    world.addParticle(ParticleTypes.FLAME,
                            px, py, pz,
                            (this.getX() - px) * 0.1,
                            (this.getY() - py) * 0.1,
                            (this.getZ() - pz) * 0.1);
                }
            }
        }
        
        // Accretion disk particles
        for (int i = 0; i < 10; i++) {
            double angle = (age * 0.1 + i * 0.628) % (Math.PI * 2);
            double diskRadius = currentSize * 2.5;
            double wobble = Math.sin(age * 0.2 + i) * 0.3;
            
            world.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    this.getX() + Math.cos(angle) * diskRadius,
                    this.getY() + wobble,
                    this.getZ() + Math.sin(angle) * diskRadius,
                    -Math.sin(angle) * 0.1, 0, Math.cos(angle) * 0.1);
        }
    }

    private void explodeAndCreateCrater() {
        if (!(this.getWorld() instanceof ServerWorld serverWorld)) return;

        // CINEMATIC EXPLOSION SEQUENCE
        
        // 1. Play multiple layered explosion sounds
        serverWorld.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.BLOCKS, 6.0F, 0.3F);
        serverWorld.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.ENTITY_WITHER_BREAK_BLOCK, SoundCategory.BLOCKS, 4.0F, 0.5F);
        serverWorld.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.WEATHER, 5.0F, 0.6F);

        // 2. Destroy all orbiting falling blocks
        Box destroyBox = new Box(
                this.getX() - SUCTION_RADIUS * 2, this.getY() - SUCTION_RADIUS * 2, this.getZ() - SUCTION_RADIUS * 2,
                this.getX() + SUCTION_RADIUS * 2, this.getY() + SUCTION_RADIUS * 2, this.getZ() + SUCTION_RADIUS * 2
        );
        for (Entity entity : serverWorld.getOtherEntities(this, destroyBox)) {
            if (entity instanceof FallingBlockEntity) {
                // Spawn explosion particles at each block
                serverWorld.spawnParticles(ParticleTypes.EXPLOSION,
                        entity.getX(), entity.getY(), entity.getZ(),
                        1, 0, 0, 0, 0);
                entity.discard();
            }
        }

        // 3. Create the crater with layered destruction
        BlockPos center = this.getBlockPos();

        for (int x = -CRATER_RADIUS; x <= CRATER_RADIUS; x++) {
            for (int y = -CRATER_RADIUS; y <= CRATER_RADIUS; y++) {
                for (int z = -CRATER_RADIUS; z <= CRATER_RADIUS; z++) {
                    double distance = Math.sqrt(x * x + y * y + z * z);

                    if (distance <= CRATER_RADIUS) {
                        BlockPos pos = center.add(x, y, z);
                        BlockState state = serverWorld.getBlockState(pos);

                        if (state.getBlock() != Blocks.BEDROCK && state.getHardness(serverWorld, pos) >= 0) {
                            // Inner crater is completely empty
                            if (distance <= CRATER_RADIUS * 0.6) {
                                serverWorld.setBlockState(pos, Blocks.AIR.getDefaultState());
                            }
                            // Middle ring - mostly destroyed
                            else if (distance <= CRATER_RADIUS * 0.85 && serverWorld.random.nextDouble() < 0.85) {
                                serverWorld.setBlockState(pos, Blocks.AIR.getDefaultState());
                            }
                            // Outer ring has randomness for natural look
                            else if (serverWorld.random.nextDouble() < 0.5) {
                                serverWorld.setBlockState(pos, Blocks.AIR.getDefaultState());
                            }
                        }
                    }
                }
            }
        }

        // 4. Massive particle explosion in waves
        // Wave 1: Central flash
        serverWorld.spawnParticles(ParticleTypes.FLASH,
                this.getX(), this.getY(), this.getZ(),
                10, 0.5, 0.5, 0.5, 0.0);
        
        // Wave 2: Explosion emitters
        serverWorld.spawnParticles(ParticleTypes.EXPLOSION_EMITTER,
                this.getX(), this.getY(), this.getZ(),
                8, 3.0, 3.0, 3.0, 0.0);
        
        // Wave 3: Outward ring of explosions
        for (int i = 0; i < 20; i++) {
            double angle = i * Math.PI * 2 / 20;
            double dist = CRATER_RADIUS * 0.7;
            serverWorld.spawnParticles(ParticleTypes.EXPLOSION,
                    this.getX() + Math.cos(angle) * dist,
                    this.getY(),
                    this.getZ() + Math.sin(angle) * dist,
                    1, 0, 0, 0, 0);
        }
        
        // Wave 4: Debris particles flying outward
        for (int i = 0; i < 100; i++) {
            double angle = serverWorld.random.nextDouble() * Math.PI * 2;
            double phi = serverWorld.random.nextDouble() * Math.PI;
            double speed = 0.5 + serverWorld.random.nextDouble() * 1.5;
            
            serverWorld.spawnParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    this.getX(), this.getY(), this.getZ(),
                    1,
                    Math.sin(phi) * Math.cos(angle) * speed,
                    Math.cos(phi) * speed * 0.5 + 0.3,
                    Math.sin(phi) * Math.sin(angle) * speed,
                    0.1);
        }
        
        // Wave 5: Soul particles for eerie effect
        serverWorld.spawnParticles(ParticleTypes.SOUL,
                this.getX(), this.getY(), this.getZ(),
                30, 4.0, 4.0, 4.0, 0.1);
        
        // Wave 6: Fire ring
        for (int i = 0; i < 30; i++) {
            double angle = i * Math.PI * 2 / 30;
            for (double dist = 2; dist < CRATER_RADIUS; dist += 3) {
                serverWorld.spawnParticles(ParticleTypes.FLAME,
                        this.getX() + Math.cos(angle) * dist,
                        this.getY() - dist * 0.3,
                        this.getZ() + Math.sin(angle) * dist,
                        2, 0.5, 0.5, 0.5, 0.05);
            }
        }

        // 5. Knockback nearby entities (but not the owner)
        Box knockbackBox = new Box(
                this.getX() - CRATER_RADIUS * 2.5, this.getY() - CRATER_RADIUS * 2.5, this.getZ() - CRATER_RADIUS * 2.5,
                this.getX() + CRATER_RADIUS * 2.5, this.getY() + CRATER_RADIUS * 2.5, this.getZ() + CRATER_RADIUS * 2.5
        );

        for (Entity entity : serverWorld.getOtherEntities(this, knockbackBox)) {
            if (entity instanceof LivingEntity living) {
                // Owner takes reduced damage and knockback
                boolean isOwnerEntity = isOwner(entity);
                
                Vec3d direction = entity.getPos().subtract(this.getPos()).normalize();
                double distance = entity.getPos().distanceTo(this.getPos());
                double knockbackStrength = Math.max(0, (CRATER_RADIUS * 2.5 - distance) / CRATER_RADIUS) * 4.0;
                
                if (isOwnerEntity) {
                    knockbackStrength *= 0.3; // Owner gets much less knockback
                }

                living.setVelocity(direction.multiply(knockbackStrength).add(0, 1.5, 0));
                living.velocityModified = true;
                
                // Damage based on distance (owner takes much less)
                float damage = (float) (30.0 * (1.0 - distance / (CRATER_RADIUS * 2.5)));
                if (isOwnerEntity) {
                    damage *= 0.1; // Owner takes only 10% damage
                }
                if (damage > 0) {
                    living.damage(serverWorld.getDamageSources().magic(), damage);
                }
            }
        }

        // 6. Drop the Nuke Launcher item at the center
        ItemEntity nukeDrop = new ItemEntity(serverWorld, 
                this.getX(), this.getY() + 1, this.getZ(),
                new ItemStack(ModItems.NUKE_LAUNCHER));
        nukeDrop.setGlowing(true);
        nukeDrop.setNeverDespawn();
        nukeDrop.setVelocity(0, 0.3, 0);
        serverWorld.spawnEntity(nukeDrop);
    }

    public float getCurrentSize() {
        return currentSize;
    }

    public int getAge() {
        return age;
    }

    @Override
    protected void initDataTracker(DataTracker.Builder builder) {
        // No data to track
    }

    @Override
    protected void readCustomDataFromNbt(NbtCompound nbt) {
        this.age = nbt.getInt("Age");
        this.currentSize = nbt.getFloat("Size");
    }

    @Override
    protected void writeCustomDataToNbt(NbtCompound nbt) {
        nbt.putInt("Age", this.age);
        nbt.putFloat("Size", this.currentSize);
    }
}
