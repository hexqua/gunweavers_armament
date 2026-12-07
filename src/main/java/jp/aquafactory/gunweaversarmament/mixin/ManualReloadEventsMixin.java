package jp.aquafactory.gunweaversarmament.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import io.redspace.irons_artifice.data.ReloadResult;
import io.redspace.irons_artifice.events.ServerEvents;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.ReloadState;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualReload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ServerEvents.class, remap = false)
abstract class ManualReloadEventsMixin {
    @WrapOperation(method = "onEntityTick", at = @At(value = "INVOKE",
            target = "Lio/redspace/irons_artifice/item/ReloadState;tickReload(Lnet/minecraft/world/item/ItemStack;Lio/redspace/irons_artifice/item/GunItem;Lnet/minecraft/world/entity/Entity;)Lio/redspace/irons_artifice/item/ReloadState;"))
    private static ReloadState gunweaversarmament$trackReload(ItemStack gun, GunItem item, Entity owner,
                                                             Operation<ReloadState> original,
                                                             @Share("manual") LocalBooleanRef manual) {
        boolean owned = owner instanceof ServerPlayer player
                && MarshalManualReload.isManual(player, gun, ReloadState.get(gun));
        var finished = original.call(gun, item, owner);
        if (owned && finished == null) {
            // Artifice は進行中の ReloadState を tick ごとに置き換える。
            MarshalManualReload.mark((ServerPlayer) owner, gun, ReloadState.get(gun));
        }
        manual.set(owned && finished != null);
        return finished;
    }

    @WrapOperation(method = "onEntityTick", at = @At(value = "INVOKE",
            target = "Lio/redspace/irons_artifice/item/GunplayManager;attemptFinishReload(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;I)Lio/redspace/irons_artifice/data/ReloadResult;"))
    private static ReloadResult gunweaversarmament$finishManualReload(LivingEntity owner, ItemStack gun, int rounds,
                                                                     Operation<ReloadResult> original,
                                                                     @Share("manual") LocalBooleanRef manual) {
        return MarshalManualReload.finish(owner, gun, manual.get(), () -> original.call(owner, gun, rounds));
    }
}
