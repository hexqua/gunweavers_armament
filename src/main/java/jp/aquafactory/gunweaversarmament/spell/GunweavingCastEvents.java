package jp.aquafactory.gunweaversarmament.spell;

import io.redspace.irons_artifice.api.GunAboutToShootEvent;
import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = GunweaversArmament.MODID)
public final class GunweavingCastEvents {
    private GunweavingCastEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void beforeCastingTick(LevelTickEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        // Spellbooks は通常優先度で発動と消費を先に処理するため、ここで中断を確定する。
        for (ServerPlayer player : level.players()) {
            MagicData data = MagicData.getPlayerMagicData(player);
            if (!data.isCasting() || !(data.getCastingSpell().getSpell() instanceof AbstractGunweavingSpell spell)) {
                continue;
            }
            CastType type = spell.getCastType();
            int remaining = data.getCastDurationRemaining();
            boolean firingThisTick = type == CastType.CONTINUOUS
                    ? remaining % MagicManager.CONTINUOUS_CAST_TICK_INTERVAL == 0 : remaining <= 0;
            // 継続詠唱は Spellbooks の発動間隔の途中でも射撃する。
            if ((firingThisTick || type == CastType.CONTINUOUS) && spell.rejectSpecialAmmo(player)) {
                Utils.serverSideCancelCast(player);
                continue;
            }
            Component failure = type != CastType.INSTANT && !AbstractGunweavingSpell.isStillHeld(player, data)
                    ? Component.translatable("ui.gunweaversarmament.canceled_by_swap")
                    : spell.checkGun(player, firingThisTick && spell.recheckShotConditionsDuringCast());
            if (failure != null) {
                if (type != CastType.CONTINUOUS) {
                    AbstractGunweavingSpell.notifyFailure(player, failure);
                }
                Utils.serverSideCancelCast(player);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void preventOrdinaryShotWhileCasting(GunAboutToShootEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || GunweavingShot.isSpellShot(player, event.getShotProfile())) {
            return;
        }

        var data = MagicData.getPlayerMagicData(player);
        if (data.isCasting() && data.getCastingSpell().getSpell() instanceof AbstractGunweavingSpell spell
                && spell.blocksOrdinaryFire()) {
            event.setCanceled(true);
            GunweavingShot.notifyBlockedShot(player, spell);
        }
    }

    @SubscribeEvent
    public static void interruptCastAfterOrdinaryShot(GunShootEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || GunweavingShot.isSpellShot(player, event.getShotProfile())) {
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
}
