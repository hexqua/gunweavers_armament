package jp.aquafactory.gunweaversarmament.mixin;

import io.redspace.irons_artifice.events.ServerEvents;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ServerEvents.class, remap = false)
abstract class BatonArtificeUseMixin {
    @Inject(method = "onOffhandItemUse", at = @At("HEAD"), cancellable = true)
    private static void gunweaversarmament$allowBaton(PlayerInteractEvent.RightClickItem event, CallbackInfo ci) {
        if (event.getHand() == InteractionHand.OFF_HAND && event.getItemStack().is(ItemRegistry.GUNWEAVERS_BATON.get())) {
            ci.cancel();
        }
    }
}
