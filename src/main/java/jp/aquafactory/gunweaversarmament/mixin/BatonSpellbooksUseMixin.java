package jp.aquafactory.gunweaversarmament.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.player.ServerPlayerEvents;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = ServerPlayerEvents.class, remap = false)
abstract class BatonSpellbooksUseMixin {
    @WrapMethod(method = "onUseItem")
    private static void gunweaversarmament$consumeBatonUse(PlayerInteractEvent.RightClickItem event, Operation<Void> original) {
        if (event.isCanceled() || !event.getItemStack().is(ItemRegistry.GUNWEAVERS_BATON.get())) {
            original.call(event);
            return;
        }

        var player = event.getEntity();
        var mainHand = player.getMainHandItem();
        if (event.getHand() == InteractionHand.OFF_HAND && mainHand.getItem() instanceof GunItem
                && GunItem.isReloading(mainHand)) {
            event.setCancellationResult(InteractionResult.CONSUME);
            event.setCanceled(true);
            return;
        }

        original.call(event);
        if (!event.isCanceled()) {
            if (!player.level().isClientSide()) {
                return;
            }
            var selection = new SpellSelectionManager(player).getSelection();
            if (selection == null || selection.spellData.equals(SpellData.EMPTY)) {
                return;
            }
        }
        event.setCancellationResult(InteractionResult.CONSUME);
        event.setCanceled(true);
    }
}
