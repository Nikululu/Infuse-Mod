package com.catadmirer.infuse.managers;

import com.catadmirer.infuse.Infuse;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Visual feedback helpers (spark clouds and passive particles). */
public final class ParticleManager {
    private ParticleManager() {
    }

    public static void spawnEffectCloud(ServerPlayer player, int rgb) {
        if (!(player.level() instanceof ServerLevel level)) return;

        DustParticleOptions dust = new DustParticleOptions(rgb, 1.5F);
        Vec3 pos = player.position();

        for (int i = 0; i < 30; i++) {
            double offsetX = (level.getRandom().nextDouble() - 0.5) * 1.2;
            double offsetY = level.getRandom().nextDouble();
            double offsetZ = (level.getRandom().nextDouble() - 0.5) * 1.2;

            level.sendParticles(dust, pos.x + offsetX, pos.y + offsetY, pos.z + offsetZ, 1, 0, 0, 0, 0);
        }
    }

    public static void spawnDustRing(ServerLevel level, Vec3 center, double radius, int points, int rgb) {
        DustParticleOptions dust = new DustParticleOptions(rgb, 1.2F);

        for (int i = 0; i < points; i++) {
            double angle = 2 * Math.PI * i / points;
            double x = center.x + radius * Math.cos(angle);
            double z = center.z + radius * Math.sin(angle);

            level.sendParticles(dust, x, center.y, z, 1, 0, 0, 0, 0);
        }
    }

    public static void spawnCursedParticles(ServerPlayer player) {
        if (!(player.level() instanceof ServerLevel level)) return;
        if (!com.catadmirer.infuse.effects.Ender.cursedPlayers.contains(player.getUUID())) return;

        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
            player.getX(), player.getY() + 1, player.getZ(), 3, 0.3, 0.5, 0.3, 0.01);
    }

    public static void shockwave(ServerLevel level, BlockPos pos, double radius) {
        level.sendParticles(ParticleTypes.EXPLOSION, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 3, radius / 4, 0.2, radius / 4, 0);
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 30, radius / 5, 0.2, radius / 5, 0.05);
    }

    public static void effectParticles(LivingEntity entity, ParticleOptions options) {
        if (!(entity.level() instanceof ServerLevel level)) return;

        level.sendParticles(options, entity.getX(), entity.getY() + 1, entity.getZ(), 2, 0.3, 0.4, 0.3, 0.01);
    }

    /** Ambient particles for an equipped effect. */
    public static void spawnEffectParticles(ServerPlayer player, com.catadmirer.infuse.effects.InfuseEffect effect) {
        if (effect == null) return;
        if (!(player.level() instanceof ServerLevel level)) return;

        if (effect.getId() == com.catadmirer.infuse.effects.EffectConstants.Id.ENDER) {
            level.sendParticles(ParticleTypes.REVERSE_PORTAL,
                player.getX(), player.getY() + 1, player.getZ(), 32, 0.3, 0.5, 0.3, 0);
            return;
        }

        level.sendParticles(new DustParticleOptions(effect.getPotionColor(), 1F), player.getX(), player.getY() + 1, player.getZ(), 2, 0.3, 0.5, 0.3, 0.1);
    }

    /** Draws a line of dust particles between two points in the same level. */
    public static void drawLine(ServerLevel level, Vec3 start, Vec3 end, int count) {
        DustParticleOptions dust = new DustParticleOptions(0xFFFFFF, 1F);
        Vec3 diff = end.subtract(start);
        int points = (int) Math.max(1, diff.length() * 10);

        for (int i = 0; i < points; i++) {
            Vec3 pos = start.add(diff.scale((double) i / points));
            level.sendParticles(dust, pos.x, pos.y, pos.z, count, 0, 0, 0, 0);
        }

        level.sendParticles(dust, end.x, end.y, end.z, count, 0, 0, 0, 0);
    }
}
