package com.example.supercars.client;

import com.example.supercars.Supercars;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = Supercars.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    public static final KeyMapping LIGHTS = new KeyMapping("key.supercars.lights", GLFW.GLFW_KEY_G, "key.categories.supercars");
    public static final KeyMapping HORN = new KeyMapping("key.supercars.horn", GLFW.GLFW_KEY_H, "key.categories.supercars");

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Supercars.JESKO.get(), CarRenderer::new);
        event.registerEntityRenderer(Supercars.DIVO.get(), CarRenderer::new);
    }

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent event) {
        event.register(LIGHTS);
        event.register(HORN);
    }
}
