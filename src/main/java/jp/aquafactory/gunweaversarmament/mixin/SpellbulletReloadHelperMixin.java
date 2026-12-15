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
    @ModifyReturnValue(method = "countSpecificBullets", at = @At("RETURN"))
    private static int gunweaversarmament$countNormalReloadAmmo(int count, Player player, String activeBulletId) {
        if (ActiveSpellBulletManager.NORMAL_BULLET.equals(activeBulletId) && gunweaversarmament$isNormalSelected(player)) {
            return MarshalManualReload.addSpellbulletReloadAmmo(player, count);
        }
        return count;
    }

    @WrapMethod(method = "smartConsumeAndRecord")
    private static void gunweaversarmament$consumeNormalReloadAmmo(Player player, ItemStack gunStack, int amount,
                                                                   Operation<Void> original) {
        if (!gunweaversarmament$isNormalSelected(player)) {
            original.call(player, gunStack, amount);
            return;
        }
        int fromBook = MarshalManualReload.consumeSpellbulletReloadAmmo(player, gunStack, amount,
                physical -> original.call(player, gunStack, physical));
        if (fromBook > 0) {
            var component = ModDataComponents.LOADED_SPELLS.get();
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
