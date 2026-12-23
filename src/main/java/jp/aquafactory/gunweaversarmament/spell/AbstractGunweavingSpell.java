package jp.aquafactory.gunweaversarmament.spell;

import io.redspace.irons_artifice.api.AmmoEvent;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.ICastData;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.compat.SpellbulletChamber;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = GunweaversArmament.MODID)
public abstract class AbstractGunweavingSpell extends AbstractSpell {
    protected enum Ammunition {
        NORMAL,
        FREE
    }

    protected enum OrdinaryFireDuringCast {
        BLOCK,
        INTERRUPT
    }

    protected enum FireDelay {
        RESPECT,
        IGNORE
    }

    protected FireDelay fireDelay() {
        return FireDelay.RESPECT;
    }

    protected OrdinaryFireDuringCast ordinaryFireDuringCast() {
        return OrdinaryFireDuringCast.BLOCK;
    }

    public final boolean blocksOrdinaryFire() {
        return ordinaryFireDuringCast() == OrdinaryFireDuringCast.BLOCK;
    }

    public boolean controlsContinuousFire() {
        return false;
    }

    @Override
    public final boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity caster, MagicData magicData) {
        if (!(caster instanceof ServerPlayer player)) {
            return false;
        }
        if (rejectSpecialAmmo(player)) {
            return false;
        }
        Component failure = checkCastStart(player);
        if (failure == null) {
            failure = checkGun(player, true);
        }
        if (failure != null) {
            notifyFailure(player, failure);
            return false;
        }
        return true;
    }

    @Override
    public void onServerPreCast(Level level, int spellLevel, LivingEntity caster, @Nullable MagicData magicData) {
        if (caster instanceof ServerPlayer player && magicData != null && getCastType() != CastType.INSTANT) {
            magicData.setAdditionalCastData(createHeldGun(player));
        }
        super.onServerPreCast(level, spellLevel, caster, magicData);
    }

    protected final boolean fireGun(ServerPlayer player, MagicData magicData, Ammunition ammunition,
                                    @Nullable Float downwardBlowbackMultiplier) {
        return fireGun(player, magicData, ammunition, downwardBlowbackMultiplier, 1.0F);
    }

    protected final boolean fireGun(ServerPlayer player, MagicData magicData, Ammunition ammunition,
                                    @Nullable Float downwardBlowbackMultiplier, float damageMultiplier) {
        return fireGun(player, magicData, ammunition, downwardBlowbackMultiplier, damageMultiplier, null);
    }

    protected final boolean firePrecisionShot(ServerPlayer player, MagicData magicData, float spreadMultiplier) {
        return fireGun(player, magicData, Ammunition.NORMAL, null, 1.0F, spreadMultiplier);
    }

    protected final boolean fireCondensedShot(ServerPlayer player, MagicData magicData, float spellPower) {
        return isStillHeld(player, magicData) && GunweavingShot.fireCondensedShot(player, fireDelay(), spellPower);
    }

    protected final boolean fireSparkChainShot(ServerPlayer player, MagicData magicData, int baseChainCount) {
        return isStillHeld(player, magicData) && GunweavingShot.fireSparkChainShot(player, fireDelay(), baseChainCount);
    }

    private boolean fireGun(ServerPlayer player, MagicData magicData, Ammunition ammunition,
                            @Nullable Float downwardBlowbackMultiplier, float damageMultiplier,
                            @Nullable Float precisionSpreadMultiplier) {
        return (getCastType() == CastType.INSTANT || isStillHeld(player, magicData))
                && GunweavingShot.fire(player, ammunition, fireDelay(), downwardBlowbackMultiplier, damageMultiplier,
                        precisionSpreadMultiplier, 1.0F);
    }

    protected final boolean fireBurstOpeningShot(ServerPlayer player, MagicData magicData,
                                                 float damageMultiplier, float recoilMultiplier) {
        return isStillHeld(player, magicData)
                && GunweavingShot.fire(player, Ammunition.NORMAL, FireDelay.RESPECT, null, damageMultiplier,
                        null, recoilMultiplier);
    }

    private @Nullable Component checkGun(ServerPlayer player, boolean firing) {
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof GunItem gun)) {
            return Component.translatable("ui.gunweaversarmament.require_firearm", getDisplayName(player));
        }
        if (GunItem.isReloading(stack)) {
            return Component.translatable("ui.gunweaversarmament.failed_by_reloading", getDisplayName(player));
        }
        if (firing && fireDelay() == FireDelay.RESPECT && FireDelayState.isActive(player, stack)) {
            return Component.translatable("ui.gunweaversarmament.failed_by_firerate", getDisplayName(player));
        }
        return firing ? checkShotConditions(player, stack, gun) : null;
    }

    protected @Nullable Component checkShotConditions(ServerPlayer player, ItemStack stack, GunItem gun) {
        return null;
    }

    protected @Nullable Component checkCastStart(ServerPlayer player) {
        return null;
    }

    protected HeldGun createHeldGun(ServerPlayer player) {
        return new HeldGun(player);
    }

    protected boolean recheckShotConditionsDuringCast() {
        return true;
    }

    protected final @Nullable Component checkShotAmmo(ServerPlayer player, ShotProfile profile) {
        // 空の弾倉でも、Assortie のように予備弾を選べる銃は詠唱できる。
        if (profile.magazineContents().isEmpty()
                && NeoForge.EVENT_BUS.post(new AmmoEvent.Amount(player, profile, 1)).getAmmoToConsume() > 0) {
            return Component.translatable("ui.gunweaversarmament.insufficient_ammo", getDisplayName(player));
        }
        return null;
    }

    private boolean rejectSpecialAmmo(ServerPlayer player) {
        if (!SpellbulletChamber.hasSpecialAmmo(player.getMainHandItem())) {
            return false;
        }
        notifyFailure(player, Component.translatable("ui.gunweaversarmament.failed_by_spellbullet",
                getDisplayName(player)));
        return true;
    }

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
            Component failure = type != CastType.INSTANT && !isStillHeld(player, data)
                    ? Component.translatable("ui.gunweaversarmament.canceled_by_swap")
                    : spell.checkGun(player, firingThisTick && spell.recheckShotConditionsDuringCast());
            if (failure != null) {
                if (type != CastType.CONTINUOUS) {
                    notifyFailure(player, failure);
                }
                Utils.serverSideCancelCast(player);
            }
        }
    }

    private static boolean isStillHeld(ServerPlayer player, MagicData data) {
        return data.getAdditionalCastData() instanceof HeldGun heldGun
                && heldGun.matches(player);
    }

    static void notifyFailure(ServerPlayer player, Component failure) {
        player.displayClientMessage(failure.copy().withStyle(ChatFormatting.RED), true);
    }

    protected static class HeldGun implements ICastData {
        private final ItemStack stack;
        private final int slot;

        protected HeldGun(ServerPlayer player) {
            stack = player.getMainHandItem();
            slot = player.getInventory().selected;
        }

        protected boolean matches(ServerPlayer player) {
            return player.getInventory().selected == slot && player.getMainHandItem() == stack;
        }

        @Override
        public void reset() {
        }
    }
}
