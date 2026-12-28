package com.example.supercars.client;

import com.example.supercars.CarEntity;
import com.example.supercars.Supercars;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

@Mod.EventBusSubscriber(modid = Supercars.MODID, value = Dist.CLIENT)
public class ClientEvents {
    private static final Map<CarEntity, EngineSound> SOUNDS = new HashMap<>();
    private static boolean wasBraking;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            SOUNDS.clear();
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            if (mc.player.getVehicle() instanceof CarEntity car && car.getControllingPassenger() == mc.player) {
                drive(mc, car);
            }
            return;
        }
        SOUNDS.entrySet().removeIf(e -> e.getKey().isRemoved() || e.getValue().isStopped() || !e.getKey().engineOn());
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (entity instanceof CarEntity car && car.engineOn() && car.engineTicks > 25 && !SOUNDS.containsKey(car)) {
                EngineSound sound = new EngineSound(car);
                SOUNDS.put(car, sound);
                mc.getSoundManager().play(sound);
            }
        }
    }

    private static void drive(Minecraft mc, CarEntity car) {
        var input = mc.player.input;
        car.forward = input.up;
        car.back = input.down;
        car.left = input.left;
        car.right = input.right;
        car.handbrake = input.jumping;

        boolean braking = input.jumping || (input.down && car.speed > 0) || (input.up && car.speed < 0);
        if (braking != wasBraking || braking != car.braking() && car.tickCount % 10 == 0) {
            Supercars.CHANNEL.sendToServer(new Supercars.Action(braking ? 2 : 3));
            wasBraking = braking;
        }
        while (ClientSetup.LIGHTS.consumeClick()) Supercars.CHANNEL.sendToServer(new Supercars.Action(0));
        while (ClientSetup.HORN.consumeClick()) Supercars.CHANNEL.sendToServer(new Supercars.Action(1));
    }
}
