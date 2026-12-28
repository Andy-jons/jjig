package com.example.supercars;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(Supercars.MODID)
public class Supercars {
    public static final String MODID = "supercars";

    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final RegistryObject<EntityType<CarEntity>> JESKO = car("jesko");
    public static final RegistryObject<EntityType<CarEntity>> DIVO = car("divo");

    public static final RegistryObject<Item> JESKO_ITEM = ITEMS.register("jesko", () -> new CarItem(JESKO));
    public static final RegistryObject<Item> DIVO_ITEM = ITEMS.register("divo", () -> new CarItem(DIVO));

    public static final RegistryObject<SoundEvent> JESKO_ENGINE = sound("jesko_engine");
    public static final RegistryObject<SoundEvent> JESKO_START = sound("jesko_start");
    public static final RegistryObject<SoundEvent> JESKO_STOP = sound("jesko_stop");
    public static final RegistryObject<SoundEvent> DIVO_ENGINE = sound("divo_engine");
    public static final RegistryObject<SoundEvent> DIVO_START = sound("divo_start");
    public static final RegistryObject<SoundEvent> DIVO_STOP = sound("divo_stop");
    public static final RegistryObject<SoundEvent> HORN = sound("horn");
    public static final RegistryObject<SoundEvent> CLICK = sound("click");

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.supercars"))
            .icon(() -> new ItemStack(JESKO_ITEM.get()))
            .displayItems((params, out) -> {
                out.accept(JESKO_ITEM.get());
                out.accept(DIVO_ITEM.get());
            })
            .build());

    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MODID, "main"), () -> "1", "1"::equals, "1"::equals);

    public Supercars() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENTITIES.register(bus);
        ITEMS.register(bus);
        SOUNDS.register(bus);
        TABS.register(bus);

        CHANNEL.registerMessage(0, Action.class,
                (msg, buf) -> buf.writeByte(msg.id()),
                (FriendlyByteBuf buf) -> new Action(buf.readByte()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer player = ctx.get().getSender();
                        if (player != null && player.getVehicle() instanceof CarEntity car
                                && car.getControllingPassenger() == player) {
                            car.handleAction(msg.id());
                        }
                    });
                    ctx.get().setPacketHandled(true);
                });
    }

    /** 0 = lights, 1 = horn, 2 = brake on, 3 = brake off */
    public record Action(int id) {}

    private static RegistryObject<EntityType<CarEntity>> car(String name) {
        return ENTITIES.register(name, () -> EntityType.Builder.<CarEntity>of(CarEntity::new, MobCategory.MISC)
                .sized(2.4F, 1.4F).clientTrackingRange(10).updateInterval(1).build(name));
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(MODID, name)));
    }
}
