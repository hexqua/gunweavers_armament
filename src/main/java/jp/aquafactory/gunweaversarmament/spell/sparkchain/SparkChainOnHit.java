package jp.aquafactory.gunweaversarmament.spell.sparkchain;

import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.gun.HitEntityAccumulator;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.menu.GunContainer;
import io.redspace.irons_artifice.modifier.OnHitEffect;
import io.redspace.irons_artifice.modifier.modifiers.ChainLightningModifier;
import io.redspace.irons_artifice.modifier.on_hit_handlers.ChainLightningOnHit;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.irons_artifice.utils.Utils;
import jp.aquafactory.gunweaversarmament.registry.MagicRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

record SparkChainOnHit(int chainCount, float damageMultiplier) implements OnHitEffect {
    private static final double RADIUS = ChainLightningOnHit.RADIUS;
    private static final double PARTICLES_PER_BLOCK = 6.0;

    static int countCores(ItemStack stack) {
        if (!(stack.getItem() instanceof GunItem)) {
            return 0;
        }
        var modifiers = new GunContainer(stack);
        int cores = 0;
        for (int slot = 0; slot < modifiers.getContainerSize(); slot++) {
            if (modifiers.getItem(slot).is(IronsArtificeItems.CHAIN_LIGHTNING.get())) {
                cores++;
            }
        }
        return cores;
    }

    static int damagePercent(int cores) {
        return cores == 0 ? 25 : 40;
    }

    static int chainCount(int baseChainCount, int cores) {
        return (int) Math.min(Integer.MAX_VALUE, baseChainCount + (long) cores * ChainLightningOnHit.CHAIN_COUNT);
    }

    static void prepare(ShotProfile profile, int baseChainCount) {
        int cores = countCores(profile.itemStack());
        profile.modify(ShotComponents.ON_HIT, effects -> {
            effects.remove(ChainLightningOnHit.class);
            effects.add(new SparkChainOnHit(chainCount(baseChainCount, cores), damagePercent(cores) / 100.0F));
        });
        if (cores == 0) {
            profile.modify(ShotComponents.PARTICLE_TRAIL, trail -> trail.add(ChainLightningModifier.LIGHTNING_EMITTER.get()));
            profile.modify(ShotComponents.MUZZLE_FLASH, flash -> flash.addTint(ChainLightningModifier.MUZZLE_FLASH_COLOR));
        }
    }

    @Override
    public void onHit(ServerLevel level, Bullet bullet, HitResult hit, HitEntityAccumulator accumulator) {
        Entity owner = bullet.getOwner();
        float damage = bullet.resolveDamage() * damageMultiplier;
        if (owner == null || !(damage > 0.0F)) {
            return;
        }

        Vec3 impact = hit.getLocation();
        var candidates = new ArrayList<>(findTargets(level, bullet, owner, impact));
        candidates.removeIf(accumulator::contains);
        if (candidates.isEmpty()) {
            return;
        }

        var random = bullet.getRandom();
        var source = new DamageSource(level.registryAccess().holderOrThrow(MagicRegistry.SPARK_CHAIN), bullet, owner);
        var firstTargets = new ArrayList<Entity>();
        int remaining = chainCount;
        while (remaining > 0 && !candidates.isEmpty()) {
            Entity target = candidates.remove(random.nextInt(candidates.size()));
            if (Utils.canHarm(owner, target)) {
                discharge(level, source, accumulator, impact, target, damage, PARTICLES_PER_BLOCK);
                firstTargets.add(target);
                remaining--;
            }
        }
        if (remaining == 0 || firstTargets.isEmpty()) {
            return;
        }

        // 再放電では命中済みの相手も候補に戻し、現在の放電元だけを除外する。
        Entity origin = firstTargets.get(random.nextInt(firstTargets.size()));
        double density = PARTICLES_PER_BLOCK;
        for (int hop = 0; hop < remaining; hop++) {
            damage *= 0.5F;
            if (damage <= 0.0F) {
                break;
            }
            Vec3 center = origin.getBoundingBox().getCenter();
            var targets = findTargets(level, origin, owner, center);
            if (targets.isEmpty()) {
                break;
            }
            Entity target = targets.get(random.nextInt(targets.size()));
            density *= 0.5;
            discharge(level, source, accumulator, center, target, damage, density);
            origin = target;
        }
    }

    private static List<Entity> findTargets(ServerLevel level, Entity origin, Entity owner, Vec3 center) {
        AABB area = AABB.ofSize(center, RADIUS + 2, RADIUS + 2, RADIUS + 2);
        return level.getEntities(origin, area, target -> target.isAlive()
                && target.canBeHitByProjectile()
                && Utils.canHarm(owner, target)
                && target.getBoundingBox().getCenter().distanceToSqr(center) < RADIUS * RADIUS
                && Utils.hasLineOfSight(origin, target));
    }

    private static void discharge(ServerLevel level, DamageSource source, HitEntityAccumulator accumulator,
                                  Vec3 origin, Entity target, float damage, double density) {
        Vec3 destination = target.getBoundingBox().getCenter();
        // Iron's Spells 'n Spellbooksの魔法ダメージ扱いとせず、帯電コアモディファイア同様hurtでダメージを与える.
        // 魔法ダメージイベントも通知しない.
        if (target.hurt(source, damage)) {
            accumulator.add(target);
        }
        int particles = Math.max(1, (int) Math.ceil(origin.distanceTo(destination) * density));
        for (int i = 0; i < particles; i++) {
            Vec3 point = origin.lerp(destination, (i + 0.5) / particles);
            Utils.spawnParticles(level, ChainLightningModifier.LIGHTNING_TRAIL.get(),
                    point.x, point.y, point.z, 1, 0, 0, 0, 0.01, true);
        }
    }
}
