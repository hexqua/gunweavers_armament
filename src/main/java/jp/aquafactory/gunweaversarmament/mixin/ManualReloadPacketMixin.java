package jp.aquafactory.gunweaversarmament.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.redspace.irons_artifice.data.ReloadResult;
import io.redspace.irons_artifice.network.packets.ServerboundReloadGunPacket;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualReload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ServerboundReloadGunPacket.class, remap = false)
abstract class ManualReloadPacketMixin {
    @WrapOperation(method = "handle", at = @At(value = "INVOKE",
            target = "Lio/redspace/irons_artifice/item/GunplayManager;attemptStartReload(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Lio/redspace/irons_artifice/data/ReloadResult;"))
    private static ReloadResult gunweaversarmament$startManualReload(LivingEntity living, ItemStack gun,
                                                                    Operation<ReloadResult> original) {
        return MarshalManualReload.start((ServerPlayer) living, gun, () -> original.call(living, gun));
    }
}
