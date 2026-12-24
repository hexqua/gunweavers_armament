package jp.aquafactory.gunweaversarmament.spell;

import io.redspace.irons_artifice.api.AmmoEvent;
import io.redspace.irons_artifice.api.GunAboutToShootEvent;
import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.data.FireMode;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.data.ValueModifier;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.FireOutcome;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.utils.RecoilHelper;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.util.Utils;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.network.GunShotPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoItem;

@EventBusSubscriber(modid = GunweaversArmament.MODID)
public final class GunweavingShot {
    private static final ThreadLocal<GunweavingShot> ACTIVE = new ThreadLocal<>();
    private static final Vec3 DOWN = new Vec3(0, -1, 0);

    private final ServerPlayer shooter;
    private final ItemStack gun;
    private final int slot;
    private final AbstractGunweavingSpell.Ammunition ammunition;
    private final AbstractGunweavingSpell.FireDelay fireDelay;
    private final @Nullable Float downwardBlowbackMultiplier;
    private final float damageMultiplier;
    private final @Nullable Float precisionSpreadMultiplier;
    private final float recoilMultiplier;
    private final @Nullable Double fireRateMultiplier;
    private final @Nullable CondenseBulletShot condensedShot;
    private final @Nullable MagicData jointMagazineCast;
    private final @Nullable Integer sparkChainCount;
    private boolean enteredContinuousShot;
    private ShotProfile profile;
    private Vec2 permanentRecoil = Vec2.ZERO;
    private Vec2 cameraRecoil = Vec2.ZERO;

    private GunweavingShot(ServerPlayer shooter, AbstractGunweavingSpell.Ammunition ammunition,
                           AbstractGunweavingSpell.FireDelay fireDelay, @Nullable Float downwardBlowbackMultiplier,
                           float damageMultiplier, @Nullable Float precisionSpreadMultiplier, float recoilMultiplier,
                           @Nullable Double fireRateMultiplier, @Nullable CondenseBulletShot condensedShot,
                           @Nullable MagicData jointMagazineCast, @Nullable Integer sparkChainCount) {
        this.shooter = shooter;
        this.gun = shooter.getMainHandItem();
        this.slot = shooter.getInventory().selected;
        this.ammunition = ammunition;
        this.fireDelay = fireDelay;
        this.downwardBlowbackMultiplier = downwardBlowbackMultiplier;
        this.damageMultiplier = damageMultiplier;
        this.precisionSpreadMultiplier = precisionSpreadMultiplier;
        this.recoilMultiplier = recoilMultiplier;
        this.fireRateMultiplier = fireRateMultiplier;
        this.condensedShot = condensedShot;
        this.jointMagazineCast = jointMagazineCast;
        this.sparkChainCount = sparkChainCount;
    }

    static boolean fire(ServerPlayer shooter, AbstractGunweavingSpell.Ammunition ammunition,
                        AbstractGunweavingSpell.FireDelay fireDelay, @Nullable Float downwardBlowbackMultiplier,
                        float damageMultiplier, @Nullable Float precisionSpreadMultiplier, float recoilMultiplier) {
        return fire(new GunweavingShot(shooter, ammunition, fireDelay, downwardBlowbackMultiplier, damageMultiplier,
                precisionSpreadMultiplier, recoilMultiplier, null, null, null, null)).fired();
    }

    static FireOutcome fireTurretShot(ServerPlayer shooter, AbstractGunweavingSpell.FireDelay fireDelay,
                                      double fireRateMultiplier, float recoilMultiplier) {
        return fire(new GunweavingShot(shooter, AbstractGunweavingSpell.Ammunition.NORMAL, fireDelay,
                null, 1.0F, null, recoilMultiplier, fireRateMultiplier, null, null, null));
    }

    static boolean fireCondensedShot(ServerPlayer shooter, AbstractGunweavingSpell.FireDelay fireDelay,
                                      float spellPower) {
        return fire(new GunweavingShot(shooter, AbstractGunweavingSpell.Ammunition.NORMAL, fireDelay,
                null, 1.0F, null, 1.0F, null, new CondenseBulletShot(spellPower), null, null)).fired();
    }

    static boolean fireSparkChainShot(ServerPlayer shooter, AbstractGunweavingSpell.FireDelay fireDelay,
                                     int baseChainCount) {
        return fire(new GunweavingShot(shooter, AbstractGunweavingSpell.Ammunition.NORMAL, fireDelay,
                null, 1.0F, null, 1.0F, null, null, null, baseChainCount)).fired();
    }

    static FireOutcome fireJointMagazineShot(ServerPlayer shooter, MagicData magicData,
                                            AbstractGunweavingSpell.FireDelay fireDelay) {
        return fire(new GunweavingShot(shooter, AbstractGunweavingSpell.Ammunition.FREE, fireDelay,
                null, 1.0F, null, 1.0F, null, null, magicData, null));
    }

    private static FireOutcome fire(GunweavingShot shot) {
        var shooter = shot.shooter;
        var previous = ACTIVE.get();
        ACTIVE.set(shot);
        try {
            Vec3 direction = shot.downwardBlowbackMultiplier == null ? shooter.getLookAngle() : DOWN;
            FireOutcome outcome = GunplayManager.tryFire(shooter, direction);
            if (!outcome.fired()) {
                return outcome;
            }
            var delay = FireDelayState.get(shooter);
            // 一射ごとに同期し、継続詠唱の装備記録や各魔法の詠唱データを上書きしない。
            PacketDistributor.sendToPlayer(shooter, new GunShotPayload(GeoItem.getId(shot.gun), shot.slot,
                    delay.duration(), delay.pitchMultiplier(), shot.permanentRecoil, shot.cameraRecoil));
            return outcome;
        } finally {
            if (previous == null) {
                ACTIVE.remove();
            } else {
                ACTIVE.set(previous);
            }
        }
    }

    public static boolean blocksContinuousFireInput(LivingEntity shooter) {
        if (!(shooter instanceof ServerPlayer player)) {
            return false;
        }
        var data = MagicData.getPlayerMagicData(player);
        if (!data.isCasting() || !(data.getCastingSpell().getSpell() instanceof AbstractGunweavingSpell spell)
                || !spell.controlsContinuousFire()) {
            return false;
        }
        var shot = ACTIVE.get();
        if (shot == null || shot.shooter != player || shot.gun != player.getMainHandItem()
                || (shot.fireRateMultiplier == null && shot.jointMagazineCast == null)
                || shot.enteredContinuousShot) {
            return true;
        }
        // イベントのリスナーから同じ銃の射撃が再入しても、許可は一射で使い切る。
        shot.enteredContinuousShot = true;
        return false;
    }

    public static boolean payForJointMagazineShot(LivingEntity shooter, ShotProfile profile) {
        var shot = findShot(shooter, profile);
        return shot == null || shot.jointMagazineCast == null
                || (profile.fireMode() == FireMode.AUTO
                    && JointMagazineSpell.payForShot(shot.shooter, shot.jointMagazineCast));
    }

    public static boolean ignoresFireDelay(LivingEntity shooter, ItemStack gun) {
        var shot = ACTIVE.get();
        return shot != null && shot.shooter == shooter && shot.gun == gun && shot.profile == null
                && shot.fireDelay == AbstractGunweavingSpell.FireDelay.IGNORE;
    }

    static @Nullable Component checkBlowback(ShotProfile profile) {
        if ((float) profile.value(ShotComponents.CHARACTER_BLOWBACK) > 0) {
            return null;
        }
        return Component.translatable("ui.gunweaversarmament.no_blowback", profile.itemStack().getHoverName());
    }

    @SubscribeEvent
    public static void prepareShot(AmmoEvent.Amount event) {
        var shot = ACTIVE.get();
        var profile = event.getShotProfile();
        if (shot != null && shot.profile == null && shot.shooter == event.getEntity()
                && shot.gun == profile.itemStack()) {
            shot.profile = profile;
            if (shot.ammunition == AbstractGunweavingSpell.Ammunition.FREE || shot.condensedShot != null) {
                // Assortie が予備弾を選ぶ LOWEST より先に必要弾数をゼロにする。
                event.setAmmoToConsume(0);
            }
            if (shot.recoilMultiplier != 1.0F) {
                profile.modifyValue(ShotComponents.CAMERA_RECOIL_MULTIPLIER,
                        new ValueModifier(shot.recoilMultiplier - 1.0, ValueModifier.Operation.MULTIPLY_TOTAL));
            }
            if (shot.fireRateMultiplier != null && shot.fireRateMultiplier != 1.0) {
                profile.modifyValue(ShotComponents.FIRE_RATE,
                        new ValueModifier(shot.fireRateMultiplier - 1.0, ValueModifier.Operation.MULTIPLY_TOTAL));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void validateCondensedShot(GunAboutToShootEvent event) {
        var shot = findShot(event.getEntity(), event.getShotProfile());
        if (shot != null && shot.condensedShot != null
                && !CondenseBulletShot.hasAmmo(shot.shooter, shot.gun)) {
            event.setCanceled(true);
            AbstractGunweavingSpell.notifyFailure(shot.shooter, CondenseBulletSpell.insufficientAmmo(shot.shooter));
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void prepareCondensedShot(GunShootEvent.Pre event) {
        var shot = findShot(event.getEntity(), event.getShotProfile());
        if (shot != null && shot.condensedShot != null) {
            shot.condensedShot.prepare(shot.shooter, event.getShotProfile());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void finishCondensedShot(GunShootEvent.Post event) {
        var shot = findShot(event.getEntity(), event.getShotProfile());
        if (shot != null && shot.condensedShot != null) {
            shot.condensedShot.finish(shot.shooter, shot.gun);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void preventOrdinaryShotWhileCasting(GunAboutToShootEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || isSpellShot(player, event.getShotProfile())) {
            return;
        }

        if (TripleBurstSequence.blocksOrdinaryFire(player, event.getShotProfile().itemStack())) {
            event.setCanceled(true);
            return;
        }

        var data = MagicData.getPlayerMagicData(player);
        if (data.isCasting() && data.getCastingSpell().getSpell() instanceof AbstractGunweavingSpell spell
                && spell.blocksOrdinaryFire()) {
            event.setCanceled(true);
            notifyBlockedShot(player, spell);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void validateDownwardBlowback(GunAboutToShootEvent event) {
        var shot = findShot(event.getEntity(), event.getShotProfile());
        if (shot != null && shot.downwardBlowbackMultiplier != null) {
            var failure = checkBlowback(event.getShotProfile());
            if (failure != null) {
                event.setCanceled(true);
                AbstractGunweavingSpell.notifyFailure(shot.shooter, failure);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void applySpellShotEffects(GunShootEvent.Pre event) {
        var profile = event.getShotProfile();
        var shot = findShot(event.getEntity(), profile);
        if (shot == null) {
            return;
        }
        if (shot.damageMultiplier != 1.0F) {
            profile.modifyValue(ShotComponents.DAMAGE,
                    new ValueModifier(shot.damageMultiplier - 1.0, ValueModifier.Operation.MULTIPLY_TOTAL));
        }
        if (shot.precisionSpreadMultiplier != null) {
            profile.modifyValue(ShotComponents.GRAVITY, new ValueModifier(-1.0, ValueModifier.Operation.MULTIPLY_TOTAL));
        }
        if (shot.downwardBlowbackMultiplier != null) {
            event.setDirection(DOWN);
            profile.modifyValue(ShotComponents.CHARACTER_BLOWBACK,
                    new ValueModifier(shot.downwardBlowbackMultiplier - 1.0, ValueModifier.Operation.MULTIPLY_TOTAL));
        }
        if (shot.sparkChainCount != null) {
            SparkChainOnHit.prepare(profile, shot.sparkChainCount);
        }
    }

    public static Vec3 blowbackLookDirection(LivingEntity shooter, ShotProfile profile, Vec3 lookDirection) {
        var shot = findShot(shooter, profile);
        return shot != null && shot.downwardBlowbackMultiplier != null ? DOWN : lookDirection;
    }

    public static @Nullable Float precisionSpread(Entity shooter, ShotProfile profile) {
        var shot = findShot(shooter, profile);
        if (shot == null || shot.precisionSpreadMultiplier == null) {
            return null;
        }
        float baseSpread = Math.max(0.0F, (float) profile.value(ShotComponents.SPREAD));
        if (shooter.isCrouching()) {
            // Artifice と同じしゃがみ補正を、姿勢以外の拡散ペナルティを加える前の値に適用する。
            baseSpread *= 0.667F;
        }
        float spread = baseSpread * shot.precisionSpreadMultiplier;
        int count = Math.max(1, (int) Math.round(profile.value(ShotComponents.PROJECTILE_COUNT)));
        return count >= 2 ? Math.max(spread, Math.min(baseSpread, PrecisionShotSpell.MULTI_PROJECTILE_MIN_SPREAD))
                : spread;
    }

    @SubscribeEvent
    public static void interruptCastAfterOrdinaryShot(GunShootEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || isSpellShot(player, event.getShotProfile())) {
            return;
        }
        var data = MagicData.getPlayerMagicData(player);
        if (data.isCasting() && data.getCastingSpell().getSpell() instanceof AbstractGunweavingSpell spell
                && spell.ordinaryFireDuringCast() == AbstractGunweavingSpell.OrdinaryFireDuringCast.INTERRUPT) {
            Utils.serverSideCancelCast(player);
            player.displayClientMessage(
                    Component.translatable("ui.gunweaversarmament.canceled_by_fire", spell.getDisplayName(player))
                            .withStyle(ChatFormatting.RED), true);
        }
    }

    private static boolean isSpellShot(ServerPlayer player, ShotProfile profile) {
        return findShot(player, profile) != null;
    }

    private static @Nullable GunweavingShot findShot(Entity shooter, ShotProfile profile) {
        var shot = ACTIVE.get();
        return shot != null && shot.shooter == shooter && shot.profile == profile ? shot : null;
    }

    public static void notifyBlockedShot(Player player, AbstractGunweavingSpell spell) {
        player.displayClientMessage(
                Component.translatable("ui.gunweaversarmament.fire_blocked_by_casting", spell.getDisplayName(player))
                        .withStyle(ChatFormatting.RED), true);
    }

    public static void captureRecoil(LivingEntity shooter, ShotProfile profile) {
        var shot = findShot(shooter, profile);
        if (shot != null) {
            shot.permanentRecoil = RecoilHelper.calculatePermanentRecoil(profile);
            shot.cameraRecoil = RecoilHelper.calculateCameraRecoil(profile);
        }
    }
}
