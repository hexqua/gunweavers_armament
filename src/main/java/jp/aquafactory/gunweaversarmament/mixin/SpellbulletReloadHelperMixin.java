package jp.aquafactory.gunweaversarmament.mixin;

import com.ironsspellbullet.component.ModDataComponents;
import com.ironsspellbullet.component.SpellChamberData;
import com.ironsspellbullet.event.ActiveSpellBulletManager;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualReload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Collections;

@Pseudo
@Mixin(targets = "com.ironsspellbullet.event.ReloadHelper", remap = false)
abstract class SpellbulletReloadHelperMixin {
    // Heavy Artillery が装填可能な枠数に換算する前に、生成弾を足す。
    @ModifyReturnValue(method = "countSpecificBullets", at = @At("RETURN"), order = 900)
    private static int gunweaversarmament$countNormalReloadAmmo(int count, Player player, String activeBulletId) {
        if (ActiveSpellBulletManager.NORMAL_BULLET.equals(activeBulletId) && gunweaversarmament$isNormalSelected(player)) {
            return MarshalManualReload.addSpellbulletReloadAmmo(player, count);
        }
        return count;
    }

    // Heavy Artillery の支払いラッパーの外で、消費する予備弾を振り分ける。
    @WrapMethod(method = "smartConsumeAndRecord", order = 1100)
    private static void gunweaversarmament$consumeNormalReloadAmmo(Player player, ItemStack gunStack, int amount,
                                                                   Operation<Void> original) {
        if (gunStack == null || !gunweaversarmament$isNormalSelected(player)) {
            original.call(player, gunStack, amount);
            return;
        }
        var component = ModDataComponents.LOADED_SPELLS.get();
        var before = gunStack.getOrDefault(component, SpellChamberData.EMPTY);
        if (MarshalManualReload.paySpellbulletReloadCost(player, gunStack, amount,
                physical -> original.call(player, gunStack, physical))) {
            gunStack.set(component, before.withAdded(Collections.nCopies(amount, SpellChamberData.SpellSlotEntry.EMPTY)));
            return;
        }

        int fromBook = MarshalManualReload.consumeSpellbulletReloadAmmo(player, gunStack, amount,
                physical -> original.call(player, gunStack, physical));
        if (fromBook > 0) {
            var chamber = gunStack.getOrDefault(component, SpellChamberData.EMPTY);
            gunStack.set(component, chamber.withAdded(Collections.nCopies(fromBook, SpellChamberData.SpellSlotEntry.EMPTY)));
        }
    }

    @Unique
    private static boolean gunweaversarmament$isNormalSelected(Player player) {
        return player != null
                && ActiveSpellBulletManager.NORMAL_BULLET.equals(ActiveSpellBulletManager.getSelectedSpell(player.getUUID()));
    }
}
