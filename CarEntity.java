package com.example.supercars;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

public class CarEntity extends Entity {
    private static final EntityDataAccessor<Boolean> LIGHTS = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ENGINE = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BRAKE = SynchedEntityData.defineId(CarEntity.class, EntityDataSerializers.BOOLEAN);

    // Ввод водителя (заполняется только на клиенте)
    public boolean forward, back, left, right, handbrake;

    // Для анимации и звука
    public float speed, moved, wheelSpin, wheelSpinO, steer, steerO;
    public int engineTicks;

    private int lerpSteps;
    private double lerpX, lerpY, lerpZ;
    private float lerpYaw;
    private BlockPos lightPos;

    public CarEntity(EntityType<? extends CarEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
        setMaxUpStep(1.0F);
    }

    public boolean isJesko() { return getType() == Supercars.JESKO.get(); }
    public float maxSpeed() { return isJesko() ? 1.8F : 1.6F; }
    private float acceleration() { return isJesko() ? 0.022F : 0.019F; }

    public boolean lightsOn() { return entityData.get(LIGHTS); }
    public boolean engineOn() { return entityData.get(ENGINE); }
    public boolean braking() { return entityData.get(BRAKE); }

    @Override
    protected void defineSynchedData() {
        entityData.define(LIGHTS, false);
        entityData.define(ENGINE, false);
        entityData.define(BRAKE, false);
    }

    public void handleAction(int id) {
        if (id == 0) {
            entityData.set(LIGHTS, !lightsOn());
            play(Supercars.CLICK.get(), 1.0F);
        } else if (id == 1) {
            play(Supercars.HORN.get(), 2.0F);
        } else if (id == 2 || id == 3) {
            entityData.set(BRAKE, id == 2);
        }
    }

    private void play(SoundEvent sound, float volume) {
        level().playSound(null, getX(), getY(), getZ(), sound, SoundSource.NEUTRAL, volume, 1.0F);
    }

    @Override
    public void tick() {
        super.tick();

        if (isControlledByLocalInstance()) {
            lerpSteps = 0;
            syncPacketPositionCodec(getX(), getY(), getZ());
            drive();
        } else {
            setDeltaMovement(Vec3.ZERO);
            if (lerpSteps > 0) {
                double x = getX() + (lerpX - getX()) / lerpSteps;
                double y = getY() + (lerpY - getY()) / lerpSteps;
                double z = getZ() + (lerpZ - getZ()) / lerpSteps;
                setYRot(getYRot() + Mth.wrapDegrees(lerpYaw - getYRot()) / lerpSteps);
                lerpSteps--;
                setPos(x, y, z);
                setRot(getYRot(), getXRot());
            }
        }

        float rad = getYRot() * Mth.DEG_TO_RAD;
        moved = (float) ((getX() - xo) * -Mth.sin(rad) + (getZ() - zo) * Mth.cos(rad));
        wheelSpinO = wheelSpin;
        wheelSpin += moved / 0.45F;
        steerO = steer;
        float turn = Mth.wrapDegrees(getYRot() - yRotO) * (moved < 0 ? -1 : 1);
        steer += (Mth.clamp(turn * 7.0F, -30.0F, 30.0F) - steer) * 0.35F;
        engineTicks = engineOn() ? engineTicks + 1 : 0;

        if (!level().isClientSide) serverTick();
    }

    private void drive() {
        boolean driven = getControllingPassenger() != null;
        boolean gas = driven && forward;
        boolean rev = driven && back;

        if (gas) {
            speed += speed < 0 ? 0.05F : acceleration() * (1.0F - Math.max(0, speed) / maxSpeed() * 0.7F);
        } else if (rev) {
            speed -= speed > 0 ? 0.05F : 0.012F;
        } else {
            speed *= driven ? 0.985F : 0.92F;
        }
        if (driven && handbrake) speed *= 0.9F;
        if (isInWater()) speed *= 0.8F;
        speed = Mth.clamp(speed, -0.35F, maxSpeed());
        if (Math.abs(speed) < 0.004F) speed = 0;

        if (driven && speed != 0) {
            int dir = (right ? 1 : 0) - (left ? 1 : 0);
            float abs = Math.abs(speed);
            float rate = (5.0F - 3.0F * Math.min(1.0F, abs / maxSpeed())) * Math.min(1.0F, abs / 0.4F);
            setYRot(getYRot() + dir * rate * Math.signum(speed));
        }

        float rad = getYRot() * Mth.DEG_TO_RAD;
        double vy = onGround() ? -0.08 : Math.max(getDeltaMovement().y - 0.08, -2.0);
        setDeltaMovement(-Mth.sin(rad) * speed, vy, Mth.cos(rad) * speed);
        move(MoverType.SELF, getDeltaMovement());
        if (horizontalCollision) speed *= 0.5F;
        resetFallDistance();
    }

    private void serverTick() {
        boolean on = getControllingPassenger() != null;
        if (on != engineOn()) {
            entityData.set(ENGINE, on);
            if (on) play(isJesko() ? Supercars.JESKO_START.get() : Supercars.DIVO_START.get(), 1.5F);
            else {
                play(isJesko() ? Supercars.JESKO_STOP.get() : Supercars.DIVO_STOP.get(), 1.5F);
                entityData.set(BRAKE, false);
            }
        }
        updateHeadlight();
    }

    // Настоящий свет: невидимый блок света перед машиной
    private void updateHeadlight() {
        BlockPos target = null;
        if (lightsOn()) {
            float rad = getYRot() * Mth.DEG_TO_RAD;
            target = BlockPos.containing(getX() - Mth.sin(rad) * 4.5, getY() + 1.2, getZ() + Mth.cos(rad) * 4.5);
        }
        if (target != null && target.equals(lightPos) && level().getBlockState(target).is(Blocks.LIGHT)) return;
        clearHeadlight();
        if (target != null && level().isLoaded(target) && level().getBlockState(target).isAir()) {
            level().setBlock(target, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 15), 3);
            lightPos = target;
        }
    }

    private void clearHeadlight() {
        if (lightPos != null && level().isLoaded(lightPos)) {
            if (level().getBlockState(lightPos).is(Blocks.LIGHT)) level().removeBlock(lightPos, false);
            lightPos = null;
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && reason.shouldDestroy()) clearHeadlight();
        super.remove(reason);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {
        lerpX = x;
        lerpY = y;
        lerpZ = z;
        lerpYaw = yaw;
        lerpSteps = 3;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.isSecondaryUseActive()) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    // Присесть и ударить по пустой машине: забрать её обратно
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) return true;
        if (source.getEntity() instanceof Player player && player.isShiftKeyDown() && !isVehicle()) {
            if (!player.getAbilities().instabuild) spawnAtLocation(getPickResult());
            discard();
            return true;
        }
        return false;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(isJesko() ? Supercars.JESKO_ITEM.get() : Supercars.DIVO_ITEM.get());
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return getPassengers().size() < 2;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        if (!hasPassenger(passenger)) return;
        double side = getPassengers().indexOf(passenger) == 0 ? 0.45 : -0.45;
        Vec3 offset = new Vec3(side, -0.05, -0.1).yRot(-getYRot() * Mth.DEG_TO_RAD);
        move.accept(passenger, getX() + offset.x, getY() + offset.y + passenger.getMyRidingOffset(), getZ() + offset.z);
        float delta = Mth.wrapDegrees(getYRot() - yRotO);
        passenger.setYRot(passenger.getYRot() + delta);
        passenger.setYHeadRot(passenger.getYHeadRot() + delta);
        if (passenger instanceof LivingEntity living) living.setYBodyRot(getYRot());
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 side = new Vec3(2.0, 0.2, 0).yRot(-getYRot() * Mth.DEG_TO_RAD);
        Vec3 spot = position().add(side);
        AABB box = passenger.getBoundingBox().move(spot.subtract(passenger.position()));
        return level().noCollision(passenger, box) ? spot : position().add(0, 1.6, 0);
    }

    @Override
    public boolean isPickable() { return !isRemoved(); }

    @Override
    public boolean canBeCollidedWith() { return true; }

    @Override
    public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(2.0); }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        entityData.set(LIGHTS, tag.getBoolean("Lights"));
        if (tag.contains("LightPos")) lightPos = BlockPos.of(tag.getLong("LightPos"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putBoolean("Lights", lightsOn());
        if (lightPos != null) tag.putLong("LightPos", lightPos.asLong());
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
