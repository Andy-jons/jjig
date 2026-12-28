package com.example.supercars.client;

import com.example.supercars.CarEntity;
import com.example.supercars.Supercars;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

public class CarRenderer extends EntityRenderer<CarEntity> {
    // part: 0 кузов, 1 фары, 2 стоп-сигналы, 3-4 передние колёса, 5-6 задние
    private record Group(ResourceLocation texture, boolean glass, int part, float cx, float cy, float cz, float[] data) {}

    private static final Map<String, List<Group>> CACHE = new HashMap<>();

    public CarRenderer(EntityRendererProvider.Context context) {
        super(context);
        CACHE.clear();
        shadowRadius = 1.6F;
    }

    private static List<Group> load(String name) {
        return CACHE.computeIfAbsent(name, key -> {
            List<Group> groups = new ArrayList<>();
            ResourceLocation path = new ResourceLocation(Supercars.MODID, "models/car/" + key + ".bin");
            try (DataInputStream in = new DataInputStream(new GZIPInputStream(
                    Minecraft.getInstance().getResourceManager().getResourceOrThrow(path).open()))) {
                int count = in.readInt();
                for (int i = 0; i < count; i++) {
                    ResourceLocation texture = new ResourceLocation(Supercars.MODID, "textures/car/" + in.readUTF() + ".png");
                    boolean glass = in.readUnsignedByte() != 0;
                    int part = in.readUnsignedByte();
                    float cx = in.readFloat(), cy = in.readFloat(), cz = in.readFloat();
                    int vertices = in.readInt();
                    byte[] raw = new byte[vertices * 32];
                    in.readFully(raw);
                    float[] data = new float[vertices * 8];
                    java.nio.ByteBuffer.wrap(raw).asFloatBuffer().get(data);
                    groups.add(new Group(texture, glass, part, cx, cy, cz, data));
                }
            } catch (IOException e) {
                throw new RuntimeException("Cannot load car model " + key, e);
            }
            return groups;
        });
    }

    @Override
    public void render(CarEntity car, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.rotLerp(partialTick, car.yRotO, car.getYRot())));
        float spin = Mth.lerp(partialTick, car.wheelSpinO, car.wheelSpin);
        float steer = Mth.lerp(partialTick, car.steerO, car.steer);

        for (Group group : load(car.isJesko() ? "jesko" : "divo")) {
            boolean glow = (group.part == 1 && car.lightsOn())
                    || (group.part == 2 && (car.lightsOn() || car.braking()));
            pose.pushPose();
            if (group.part >= 3) {
                pose.translate(group.cx, group.cy, group.cz);
                if (group.part <= 4) pose.mulPose(Axis.YP.rotationDegrees(-steer));
                pose.mulPose(Axis.XP.rotation(spin));
                pose.translate(-group.cx, -group.cy, -group.cz);
            }
            VertexConsumer buffer = buffers.getBuffer(group.glass
                    ? RenderType.entityTranslucent(group.texture)
                    : RenderType.entityCutoutNoCull(group.texture));
            draw(group.data, buffer, pose.last().pose(), pose.last().normal(), glow ? LightTexture.FULL_BRIGHT : light);
            pose.popPose();
        }
        pose.popPose();
        super.render(car, yaw, partialTick, pose, buffers, light);
    }

    private static void draw(float[] d, VertexConsumer buffer, Matrix4f matrix, Matrix3f normal, int light) {
        // Игра рисует четырёхугольники, поэтому третья вершина треугольника повторяется
        for (int t = 0; t < d.length; t += 24) {
            for (int v = 0; v < 4; v++) {
                int i = t + Math.min(v, 2) * 8;
                buffer.vertex(matrix, d[i], d[i + 1], d[i + 2])
                        .color(255, 255, 255, 255)
                        .uv(d[i + 3], d[i + 4])
                        .overlayCoords(OverlayTexture.NO_OVERLAY)
                        .uv2(light)
                        .normal(normal, d[i + 5], d[i + 6], d[i + 7])
                        .endVertex();
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(CarEntity car) {
        return load(car.isJesko() ? "jesko" : "divo").get(0).texture();
    }
}
