package jp.aquafactory.gunweaversarmament.spell.attachfragile;

import io.redspace.irons_artifice.advancement.ShotRecord;
import io.redspace.irons_artifice.api.BulletImpactEvent;
import io.redspace.irons_artifice.damage.DamageSources;
import io.redspace.irons_artifice.entity.Bullet;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.network.FragileSpotPayload;
import jp.aquafactory.gunweaversarmament.registry.SoundRegistry;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShot;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.function.Supplier;

@EventBusSubscriber(modid = GunweaversArmament.MODID)
public final class FragileSpotHandler {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, GunweaversArmament.MODID);
    private static final Supplier<AttachmentType<FragileSpot>> SPOT = ATTACHMENTS.register("fragile_spot",
            () -> AttachmentType.builder(() -> new FragileSpot(Vec3.ZERO, 0, 0, 1)).build());
    private static final Supplier<AttachmentType<DirectHit>> HIT = ATTACHMENTS.register("fragile_hit",
            () -> AttachmentType.builder(() -> new DirectHit(-1, -1, Vec3.ZERO, null)).build());

    private static final Supplier<AttachmentType<RecentShots>> RECENT = ATTACHMENTS.register("fragile_feedback",
            () -> AttachmentType.builder(RecentShots::new).build());

    private FragileSpotHandler() {}

    static void attach(LivingEntity target, FragileSpot spot) {
        target.setData(SPOT, spot);
        PacketDistributor.sendToPlayersTrackingEntity(target, payload(target, spot));
    }

    private static FragileSpotPayload payload(LivingEntity target, FragileSpot spot) {
        return new FragileSpotPayload(target.getId(), spot.offset(), spot.start(), spot.end());
    }

    public static @Nullable FragileSpot active(LivingEntity target) {
        var spot = target.getExistingDataOrNull(SPOT);
        if (spot != null && (!target.isAlive() || target.level().getGameTime() >= spot.end())) {
            target.removeData(SPOT);
            return null;
        }
        return spot;
    }

    @SubscribeEvent
    public static void startTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getTarget() instanceof LivingEntity target) {
            var spot = active(target);
            if (spot != null) {
                PacketDistributor.sendToPlayer(player, payload(target, spot));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public static void impact(BulletImpactEvent event) {
        Bullet bullet = event.getBullet();
        if (bullet.level().isClientSide()) {
            return;
        }
        // 貫通・跳弾では同じ弾が次の衝突に進む。直前の結果を持ち越さない。
        bullet.removeData(HIT);
        if (!event.isCanceled() && event.getRayTraceResult() instanceof EntityHitResult hit
                && hit.getEntity() instanceof LivingEntity target && active(target) != null
                && !GunweavingShot.isSpellProjectile(bullet.getProfile())) {
            Vec3 point = FragileSpot.contact(target, hit.getLocation(), bullet.getDeltaMovement());
            bullet.setData(HIT, new DirectHit(target.getId(), bullet.level().getGameTime(), point, null));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void amplify(LivingIncomingDamageEvent event) {
        var source = event.getSource();
        if (!source.is(DamageSources.BULLET_DAMAGE_TYPE) || !(source.getDirectEntity() instanceof Bullet bullet)
                || bullet.level().isClientSide()) {
            return;
        }
        var hit = bullet.getExistingDataOrNull(HIT);
        var target = event.getEntity();
        if (hit == null || hit.source != null || hit.targetId != target.getId() || hit.tick != target.level().getGameTime()) {
            return;
        }
        bullet.removeData(HIT);
        var spot = active(target);
        if (spot != null && spot.matches(target, hit.point)) {
            event.setAmount(event.getAmount() * spot.multiplier());
            // キャンセルや別の追加ダメージを通知しないよう、同じダメージ処理の完了を待つ。
            bullet.setData(HIT, new DirectHit(hit.targetId, hit.tick, hit.point, source));
        }
    }

    @SubscribeEvent
    public static void feedback(LivingDamageEvent.Post event) {
        var target = event.getEntity();
        if (!(event.getSource().getDirectEntity() instanceof Bullet bullet)
                || !(target.level() instanceof ServerLevel level)) {
            return;
        }
        var hit = bullet.getExistingDataOrNull(HIT);
        if (hit == null || hit.source != event.getSource() || hit.targetId != target.getId()) {
            return;
        }
        bullet.removeData(HIT);
        if (event.getNewDamage() <= 0 || hit.tick != level.getGameTime()) {
            return;
        }

        // 同じ射撃でも、貫通した各対象にはそれぞれ着弾を表示する。
        var record = bullet.getShotRecord();
        if (target.getData(RECENT).first(record, hit.tick)) {
            level.sendParticles(ParticleTypes.CRIT, hit.point.x, hit.point.y, hit.point.z, 8, 0.1, 0.1, 0.1, 0.12);
        }
        if (event.getSource().getEntity() instanceof ServerPlayer shooter && shooter.getData(RECENT).first(record, hit.tick)) {
            shooter.playNotifySound(SoundRegistry.HIT_FRAGILE.get(), SoundSource.PLAYERS, 0.35F,
                    1.9F + level.random.nextFloat() * 0.2F);
        }
    }

    private record DirectHit(int targetId, long tick, Vec3 point, @Nullable DamageSource source) {}

    // 射手と対象は別々の履歴を持つ。記録のない外部弾のみ同一tick単位にまとめる。
    private static final class RecentShots {
        private static final int KEEP_TICKS = 200;
        private static final int MAX_SHOTS = 256;
        private final LinkedHashMap<UUID, Long> shots = new LinkedHashMap<>();
        private long untrackedTick = Long.MIN_VALUE;

        boolean first(@Nullable ShotRecord record, long now) {
            if (record == null) {
                if (untrackedTick == now) {
                    return false;
                }
                untrackedTick = now;
                return true;
            }
            while (!shots.isEmpty() && now - shots.firstEntry().getValue() >= KEEP_TICKS) {
                shots.pollFirstEntry();
            }
            if (shots.putIfAbsent(record.fireId(), now) != null) {
                return false;
            }
            if (shots.size() > MAX_SHOTS) {
                shots.pollFirstEntry();
            }
            return true;
        }
    }
}
