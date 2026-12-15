package jp.aquafactory.gunweaversarmament.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualReload;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "jp.aquafactory.artificesassorite.item.gun.GunAmmo", remap = false)
abstract class AssortieSpellbulletReloadMixin {
    @WrapOperation(method = "takeNormalForReload", at = @At(value = "INVOKE",
            target = "Ljp/aquafactory/artificesassorite/compat/SpellbulletAmmo;takeNormalAmmo(Lnet/minecraft/world/entity/player/Player;J)J"))
    private static long gunweaversarmament$takeManualReserveAmmo(Player player, long missing, Operation<Long> original) {
        return MarshalManualReload.takeAssortieReserveAmmo(player, missing, amount -> original.call(player, amount));
    }
}
