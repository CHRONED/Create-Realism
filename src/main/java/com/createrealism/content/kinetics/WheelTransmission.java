package com.createrealism.content.kinetics;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.waterwheel.WaterWheelBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

final class WheelTransmission {
    private WheelTransmission() {}

    // On a shared output, Create's source chain can lead away from the wheels.
    // Count only this row's own generation, never RPM supplied by another drive.
    static float generatedSpeed(Level level, BlockPos drive, WheelAssembly.Axle axle, int wheels) {
        float fastest = 0;
        for (int i = 0; i < wheels; i++) {
            BlockPos hub = axle.wheel(drive, i);
            if (!level.isLoaded(hub) || !(level.getBlockEntity(hub) instanceof WaterWheelBlockEntity wheel))
                break;
            float rpm = wheel.getGeneratedSpeed();
            if (Math.abs(rpm) > Math.abs(fastest)) fastest = rpm;
        }
        return fastest;
    }

    static boolean hasWheelInput(Level level, BlockPos bearing, WheelAssembly.Axle axle, int wheels) {
        Direction upstream = axle.side();
        if (!level.isLoaded(bearing) || !WheelAssembly.isBearing(level.getBlockState(bearing), upstream.getAxis())
                || !(level.getBlockEntity(bearing) instanceof KineticBlockEntity part)) return false;
        var hub = bearing.mutable();
        // Each segment must actually receive its rotation from the next one toward the wheels.
        for (int i = 0; i < axle.shafts(); i++) {
            hub.move(upstream);
            if (!hub.equals(part.source) || !level.isLoaded(hub)
                    || !WheelAssembly.isShaft(level.getBlockState(hub), upstream.getAxis())
                    || !(level.getBlockEntity(hub) instanceof KineticBlockEntity shaft)) return false;
            part = shaft;
        }
        // The driving wheel may be beyond one or more intermediate bearings.
        for (int i = 0; i < wheels; i++) {
            if (i > 0 && i % WheelAssembly.WHEELS_PER_SECTION == 0) {
                hub.move(upstream);
                if (!hub.equals(part.source) || !level.isLoaded(hub)
                        || !WheelAssembly.isBearing(level.getBlockState(hub), upstream.getAxis())
                        || !(level.getBlockEntity(hub) instanceof KineticBlockEntity support)) return false;
                part = support;
            }
            hub.move(upstream);
            if (!hub.equals(part.source) || !level.isLoaded(hub)
                    || !(level.getBlockEntity(hub) instanceof WaterWheelBlockEntity wheel)) return false;
            if (!wheel.hasSource()) return wheel.getGeneratedSpeed() != 0;
            part = wheel;
        }
        return false;
    }

    static float ratio(float rpm, int limit) {
        float speed = Math.abs(rpm);
        if (speed == 0 || !Float.isFinite(speed) || limit <= 0) return 0;
        float ratio = limit / speed;
        // RotationPropagator breaks a block even for a one-ULP overshoot.
        return speed * ratio > limit ? Math.nextDown(ratio) : ratio;
    }
}
