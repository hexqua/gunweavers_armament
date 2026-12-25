package jp.aquafactory.gunweaversarmament.spell;

import io.redspace.irons_artifice.api.AmmoEvent;
import io.redspace.irons_artifice.api.GunAboutToShootEvent;
import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.data.ComponentType;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.data.ValueModifier;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.FireOutcome;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.utils.RecoilHelper;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.network.GunShotPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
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
    private static final ComponentType<Boolean> SPELL_SHOT = new ComponentType<>(
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "spell_shot"), () -> false);
    private static final ThreadLocal<GunweavingShot> ACTIVE = new ThreadLocal<>();

    private final ServerPlayer shooter;
    private final ItemStack gun;
    private final int slot;
    private final GunweavingShotOptions options;
    private final GunweavingShotEffect effect;
    private boolean enteredContinuousShot;
    private ShotProfile profile;
    private Vec2 permanentRecoil = Vec2.ZERO;
    private Vec2 cameraRecoil = Vec2.ZERO;

    private GunweavingShot(ServerPlayer shooter, GunweavingShotOptions options, GunweavingShotEffect effect) {
        this.shooter = shooter;
        this.gun = shooter.getMainHandItem();
        this.slot = shooter.getInventory().selected;
        this.options = options;
        this.effect = effect;
    }

    public static FireOutcome fire(ServerPlayer shooter, GunweavingShotOptions options, GunweavingShotEffect effect) {
        var shot = new GunweavingShot(shooter, options, effect);
        var previous = ACTIVE.get();
        ACTIVE.set(shot);
        try {
            Vec3 direction = effect.direction(shooter.getLookAngle());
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
                || !shot.options.continuous()
                || shot.enteredContinuousShot) {
            return true;
        }
        // イベントのリスナーから同じ銃の射撃が再入しても、許可は一射で使い切る。
        shot.enteredContinuousShot = true;
        return false;
    }

    public static boolean payForShot(LivingEntity shooter, ShotProfile profile) {
        var shot = findShot(shooter, profile);
        return shot == null || shot.effect.pay(shot.shooter, profile);
    }

    public static boolean ignoresFireDelay(LivingEntity shooter, ItemStack gun) {
        var shot = ACTIVE.get();
        return shot != null && shot.shooter == shooter && shot.gun == gun && shot.profile == null
                && shot.options.delay() == GunweavingShotOptions.FireDelay.IGNORE;
    }

    @SubscribeEvent
    public static void prepareShot(AmmoEvent.Amount event) {
        var shot = ACTIVE.get();
        var profile = event.getShotProfile();
        if (shot != null && shot.profile == null && shot.shooter == event.getEntity()
                && shot.gun == profile.itemStack()) {
            shot.profile = profile;
            profile.components().set(SPELL_SHOT, true);
            if (shot.options.freeAmmo()) {
                // Assortie が予備弾を選ぶ LOWEST より先に必要弾数をゼロにする。
                event.setAmmoToConsume(0);
            }
            if (shot.options.recoil() != 1.0F) {
                profile.modifyValue(ShotComponents.CAMERA_RECOIL_MULTIPLIER,
                        new ValueModifier(shot.options.recoil() - 1.0, ValueModifier.Operation.MULTIPLY_TOTAL));
            }
            if (shot.options.fireRate() != 1.0) {
                profile.modifyValue(ShotComponents.FIRE_RATE,
                        new ValueModifier(shot.options.fireRate() - 1.0, ValueModifier.Operation.MULTIPLY_TOTAL));
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void validateEarly(GunAboutToShootEvent event) {
        validate(event, EventPriority.HIGH);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void validateLate(GunAboutToShootEvent event) {
        validate(event, EventPriority.LOWEST);
    }

    private static void validate(GunAboutToShootEvent event, EventPriority priority) {
        var shot = findShot(event.getEntity(), event.getShotProfile());
        if (shot != null) {
            var failure = shot.effect.validate(shot.shooter, event.getShotProfile(), priority);
            if (failure != null) {
                event.setCanceled(true);
                AbstractGunweavingSpell.notifyFailure(shot.shooter, failure);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void prepareEffect(GunShootEvent.Pre event) {
        var shot = findShot(event.getEntity(), event.getShotProfile());
        if (shot != null) {
            shot.effect.prepare(shot.shooter, event.getShotProfile());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void finishEffect(GunShootEvent.Post event) {
        var shot = findShot(event.getEntity(), event.getShotProfile());
        if (shot != null) {
            shot.effect.finish(shot.shooter, shot.gun);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void applySpellShotEffects(GunShootEvent.Pre event) {
        var profile = event.getShotProfile();
        var shot = findShot(event.getEntity(), profile);
        if (shot == null) {
            return;
        }
        if (shot.options.damage() != 1.0F) {
            profile.modifyValue(ShotComponents.DAMAGE,
                    new ValueModifier(shot.options.damage() - 1.0, ValueModifier.Operation.MULTIPLY_TOTAL));
        }
        shot.effect.apply(event);
    }

    public static Vec3 blowbackLookDirection(LivingEntity shooter, ShotProfile profile, Vec3 lookDirection) {
        var shot = findShot(shooter, profile);
        return shot != null ? shot.effect.direction(lookDirection) : lookDirection;
    }

    public static @Nullable Float overrideSpread(Entity shooter, ShotProfile profile) {
        var shot = findShot(shooter, profile);
        return shot == null ? null : shot.effect.spread(shooter, profile);
    }

    public static boolean isSpellProjectile(ShotProfile profile) {
        return profile.peek(SPELL_SHOT);
    }

    public static boolean isSpellShot(ServerPlayer player, ShotProfile profile) {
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
