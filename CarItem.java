package com.example.supercars;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;

public class CarItem extends Item {
    private final RegistryObject<EntityType<CarEntity>> type;

    public CarItem(RegistryObject<EntityType<CarEntity>> type) {
        super(new Item.Properties().stacksTo(1));
        this.type = type;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        CarEntity car = type.get().create(level);
        if (car == null) return InteractionResult.FAIL;
        Vec3 p = context.getClickLocation();
        float yaw = player == null ? 0 : player.getYRot();
        car.moveTo(p.x, p.y + 0.05, p.z, yaw, 0);
        if (!level.noCollision(car, car.getBoundingBox())) return InteractionResult.FAIL;
        level.addFreshEntity(car);
        if (player == null || !player.getAbilities().instabuild) context.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }
}
