package jp.aquafactory.gunweaversarmament.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.GunplayManager;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = GunplayManager.class, remap = false)
@SuppressWarnings("unused")
abstract class GunplayManagerMixin {
    @WrapOperation(method = "tryFire", at = @At(value = "INVOKE",
            target = "Lio/redspace/irons_artifice/data/RecoilState;addImpulse(Lnet/minecraft/world/entity/LivingEntity;JLio/redspace/irons_artifice/gun/ShotProfile;)V"))
    private static void gunweaversarmament$captureSpellShotRecoil(LivingEntity living, long now,
                                                                 ShotProfile shotProfile, Operation<Void> original) {
        GunweavingShot.captureRecoil(living, shotProfile);
        original.call(living, now, shotProfile);
    }
}
