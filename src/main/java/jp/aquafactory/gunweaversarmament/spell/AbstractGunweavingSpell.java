package jp.aquafactory.gunweaversarmament.spell;

import io.redspace.irons_artifice.api.AmmoEvent;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.ICastData;
import jp.aquafactory.gunweaversarmament.compat.SpellbulletChamber;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShotOptions.FireDelay;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

public abstract class AbstractGunweavingSpell extends AbstractSpell {
    protected enum OrdinaryFireDuringCast {
        BLOCK,
        INTERRUPT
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

    protected final GunweavingShotOptions shotOptions() {
        return GunweavingShotOptions.standard(fireDelay());
    }

    protected final boolean fireGun(ServerPlayer player, MagicData data, GunweavingShotOptions options,
                                    GunweavingShotEffect effect) {
        return (getCastType() == CastType.INSTANT || isStillHeld(player, data))
                && GunweavingShot.fire(player, options, effect).fired();
    }

    final @Nullable Component checkGun(ServerPlayer player, boolean firing) {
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

    final boolean rejectSpecialAmmo(ServerPlayer player) {
        if (!SpellbulletChamber.hasSpecialAmmo(player.getMainHandItem())) {
            return false;
        }
        notifyFailure(player, Component.translatable("ui.gunweaversarmament.failed_by_spellbullet",
                getDisplayName(player)));
        return true;
    }

    static boolean isStillHeld(ServerPlayer player, MagicData data) {
        return data.getAdditionalCastData() instanceof HeldGun heldGun
                && heldGun.matches(player);
    }

    public static void notifyFailure(ServerPlayer player, Component failure) {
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
