package jp.aquafactory.gunweaversarmament.spell;

import io.redspace.irons_artifice.api.AmmoEvent;
import io.redspace.irons_artifice.api.GunAboutToShootEvent;
import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.utils.RecoilHelper;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.util.Utils;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.network.GunShotPayload;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec2;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import software.bernie.geckolib.animatable.GeoItem;

@EventBusSubscriber(modid = GunweaversArmament.MODID)
public final class GunweavingShot {
    private static final ThreadLocal<GunweavingShot> ACTIVE = new ThreadLocal<>();

    private final ServerPlayer shooter;
    private final ItemStack gun;
    private final int slot;
    private final AbstractGunweavingSpell.Ammunition ammunition;
    private ShotProfile profile;
    private Vec2 permanentRecoil = Vec2.ZERO;
    private Vec2 cameraRecoil = Vec2.ZERO;

    private GunweavingShot(ServerPlayer shooter, AbstractGunweavingSpell.Ammunition ammunition) {
        this.shooter = shooter;
        this.gun = shooter.getMainHandItem();
        this.slot = shooter.getInventory().selected;
        this.ammunition = ammunition;
    }

    static boolean fire(ServerPlayer shooter, AbstractGunweavingSpell.Ammunition ammunition) {
        var shot = new GunweavingShot(shooter, ammunition);
        var previous = ACTIVE.get();
        ACTIVE.set(shot);
        try {
            if (!GunplayManager.tryFire(shooter, shooter.getLookAngle()).fired()) {
                return false;
            }
            var delay = FireDelayState.get(shooter);
            // 一射ごとに同期し、継続詠唱の装備記録や各魔法の詠唱データを上書きしない。
            PacketDistributor.sendToPlayer(shooter, new GunShotPayload(GeoItem.getId(shot.gun), shot.slot,
                    delay.duration(), delay.pitchMultiplier(), shot.permanentRecoil, shot.cameraRecoil));
            return true;
        } finally {
            if (previous == null) {
                ACTIVE.remove();
            } else {
                ACTIVE.set(previous);
            }
        }
    }

    @SubscribeEvent
    public static void prepareShot(AmmoEvent.Amount event) {
        var shot = ACTIVE.get();
        var profile = event.getShotProfile();
        if (shot != null && shot.profile == null && shot.shooter == event.getEntity()
                && shot.gun == profile.itemStack()) {
            shot.profile = profile;
            if (shot.ammunition == AbstractGunweavingSpell.Ammunition.FREE) {
                // Assortie が予備弾を選ぶ LOWEST より先に必要弾数をゼロにする。
                event.setAmmoToConsume(0);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void preventOrdinaryShotWhileCasting(GunAboutToShootEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || isSpellShot(player, event.getShotProfile())) {
            return;
        }

        var data = MagicData.getPlayerMagicData(player);
        if (data.isCasting() && data.getCastingSpell().getSpell() instanceof AbstractGunweavingSpell spell
                && spell.blocksOrdinaryFire()) {
            event.setCanceled(true);
            notifyBlockedShot(player, spell);
        }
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
        var shot = ACTIVE.get();
        return shot != null && shot.shooter == player && shot.profile == profile;
    }

    public static void notifyBlockedShot(Player player, AbstractGunweavingSpell spell) {
        player.displayClientMessage(
                Component.translatable("ui.gunweaversarmament.fire_blocked_by_casting", spell.getDisplayName(player))
                        .withStyle(ChatFormatting.RED), true);
    }

    public static void captureRecoil(LivingEntity shooter, ShotProfile profile) {
        var shot = ACTIVE.get();
        if (shot != null && shot.shooter == shooter && shot.profile == profile) {
            shot.permanentRecoil = RecoilHelper.calculatePermanentRecoil(profile);
            shot.cameraRecoil = RecoilHelper.calculateCameraRecoil(profile);
        }
    }
}
