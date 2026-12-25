package jp.aquafactory.gunweaversarmament.spell.attachfragile;

import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.data.Value;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.gun.HitEntityAccumulator;
import io.redspace.irons_artifice.modifier.OnHitEffect;
import io.redspace.irons_artifice.modifier.on_hit_handlers.FrozenShrapnelOnHit;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShotEffect;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

record AttachFragileShot(float multiplier, int duration) implements GunweavingShotEffect, OnHitEffect {
    @Override
    public void apply(GunShootEvent.Pre event) {
        var profile = event.getShotProfile();
        // IA は命中時に発射数で除算するため、単発化の前に一粒分の威力を確定する。
        double count = Math.max(1, profile.value(ShotComponents.PROJECTILE_COUNT));
        if (count > 1) {
            profile.components().set(ShotComponents.DAMAGE, Value.of(profile.value(ShotComponents.DAMAGE) / count));
        }
        profile.components().set(ShotComponents.PROJECTILE_COUNT, Value.of(1));
        profile.modify(ShotComponents.ON_HIT, effects -> {
            effects.remove(FrozenShrapnelOnHit.class);
            effects.add(this);
        });
    }

    @Override
    public void onHit(ServerLevel level, Bullet bullet, HitResult hit, HitEntityAccumulator accumulator) {
        if (hit instanceof EntityHitResult direct && direct.getEntity() instanceof LivingEntity target
                && target.isAlive() && !(target instanceof Player) && !(target instanceof ArmorStand)) {
            var point = FragileSpot.contact(target, direct.getLocation(), bullet.getDeltaMovement());
            long now = level.getGameTime();
            FragileSpotHandler.attach(target, new FragileSpot(FragileSpot.local(target, point), now, now + duration, multiplier));
        }
    }
}
