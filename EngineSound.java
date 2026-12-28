package com.example.supercars.client;

import com.example.supercars.CarEntity;
import com.example.supercars.Supercars;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

public class EngineSound extends AbstractTickableSoundInstance {
    private final CarEntity car;

    public EngineSound(CarEntity car) {
        super(car.isJesko() ? Supercars.JESKO_ENGINE.get() : Supercars.DIVO_ENGINE.get(),
                SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.car = car;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.6F;
        this.pitch = 0.7F;
        this.x = car.getX();
        this.y = car.getY();
        this.z = car.getZ();
    }

    @Override
    public void tick() {
        if (car.isRemoved() || !car.engineOn()) {
            stop();
            return;
        }
        x = car.getX();
        y = car.getY();
        z = car.getZ();
        float ratio = Math.min(1.0F, Math.abs(car.moved) / car.maxSpeed());
        // Имитация коробки передач: обороты растут и падают при переключении
        float gear = ratio * 5.0F;
        float rpm = ratio < 0.2F ? gear : 0.35F + 0.65F * (gear - (float) Math.floor(Math.min(gear, 4.99F)));
        pitch += (Mth.clamp(0.7F + rpm * 0.9F + ratio * 0.35F, 0.5F, 2.0F) - pitch) * 0.3F;
        volume = 0.6F + ratio * 0.6F;
    }
}
