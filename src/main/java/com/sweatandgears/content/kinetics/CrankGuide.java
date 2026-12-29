package com.sweatandgears.content.kinetics;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.crank.HandCrankBlock;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

// Local hint only. Create still decides which bystanders see its speed indicators.
final class CrankGuide extends TextureSheetParticle {
    private static final CrankGuide[] DOTS = new CrankGuide[13];
    private static final ResourceLocation SPRITE = ResourceLocation.withDefaultNamespace("generic_7");
    private static double angle;
    private static int direction;

    private CrankGuide(ClientLevel level, TextureAtlasSprite sprite, double x, double y, double z, float size) {
        super(level, x, y, z);
        setSprite(sprite);
        quadSize = size;
        hasPhysics = false;
    }

    static void tick(Minecraft mc, HandCrankBlockEntity crank) {
        if (mc.options.particles().get() == ParticleStatus.MINIMAL) {
            clear();
            return;
        }
        var facing = crank.getBlockState().getValue(HandCrankBlock.FACING);
        float speed = KineticBlockEntity.convertToDirection(crank.getSpeed(), facing);
        if (speed != 0) direction = speed < 0 ? 1 : -1;
        if (direction == 0) direction = 1;
        angle = (angle + direction * Math.PI / 24) % (2 * Math.PI);
        Vec3 center = crank.getBlockPos().getCenter().relative(facing, .12);
        Vec3 normal = Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 up = facing.getAxis().isVertical() ? new Vec3(0, 0, -1) : new Vec3(0, 1, 0);
        Vec3 right = up.cross(normal);
        TextureAtlasSprite sprite = null;
        for (int i = 0; i < DOTS.length; i++) {
            // Nine dots form a tapered arc. The last four form the arrowhead.
            int step = i < 9 ? i : (i - 9) / 2 + 1;
            double radius = .64 + (i < 9 ? 0 : (i % 2 == 0 ? .045 : -.045) * step);
            double a = angle - direction * step * .092;
            double vertical = radius * Math.cos(a), lateral = radius * Math.sin(a);
            double x = center.x + up.x * vertical + right.x * lateral;
            double y = center.y + up.y * vertical + right.y * lateral;
            double z = center.z + up.z * vertical + right.z * lateral;
            CrankGuide dot = DOTS[i];
            if (dot == null || !dot.isAlive()) {
                if (sprite == null) {
                    var atlas = (TextureAtlas) mc.getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES);
                    sprite = atlas.getSprite(SPRITE);
                }
                dot = new CrankGuide(mc.level, sprite, x, y, z, i < 9 ? .046f - .0035f * i : .034f);
                DOTS[i] = dot;
                mc.particleEngine.add(dot);
            } else {
                dot.xo = dot.x;
                dot.yo = dot.y;
                dot.zo = dot.z;
                dot.setPos(x, y, z);
            }
            if (speed == 0) dot.setColor(1f, .77f, .33f);
            else dot.setColor(.5f, 1f, .52f);
        }
    }

    static void clear() {
        if (direction == 0) return;
        for (int i = 0; i < DOTS.length; i++) {
            if (DOTS[i] != null) DOTS[i].remove();
            DOTS[i] = null;
        }
        direction = 0;
        angle = 0;
    }

    @Override public void tick() {} // Positions are driven by the current grip.
    @Override public int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_OPAQUE; }
}
