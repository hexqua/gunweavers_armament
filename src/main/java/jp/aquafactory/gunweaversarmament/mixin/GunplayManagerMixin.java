package jp.aquafactory.gunweaversarmament.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.FireOutcome;
import io.redspace.irons_artifice.item.GunplayManager;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GunplayManager.class, remap = false)
@SuppressWarnings("unused")
abstract class GunplayManagerMixin {
    @Inject(method = "tryFire", at = @At("HEAD"), cancellable = true)
    private static void gunweaversarmament$blockTurretInput(LivingEntity shooter, Vec3 direction,
                                                            CallbackInfoReturnable<FireOutcome> callback) {
        if (GunweavingShot.blocksTurretInput(shooter)) {
            callback.setReturnValue(FireOutcome.EVENT_CANCELLED);
        }
    }

    @WrapOperation(method = "fireShot", at = @At(value = "INVOKE",
            target = "Lio/redspace/irons_artifice/item/GunplayManager;getSpreadForEntity(Lio/redspace/irons_artifice/gun/ShotProfile;Lnet/minecraft/world/entity/Entity;)F"))
    private static float gunweaversarmament$resolveSpread(ShotProfile profile, Entity shooter, Operation<Float> original) {
        var spread = GunweavingShot.precisionSpread(shooter, profile);
        return spread != null ? spread : original.call(profile, shooter);
    }

    @WrapOperation(method = "tryFire", at = @At(value = "INVOKE",
            target = "Lio/redspace/irons_artifice/item/FireDelayState;isActive(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean gunweaversarmament$checkFireDelay(LivingEntity living, ItemStack heldGun,
                                                            Operation<Boolean> original) {
        return !GunweavingShot.ignoresFireDelay(living, heldGun) && original.call(living, heldGun);
    }

    @WrapOperation(method = "applyCharacterBlowback", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getForward()Lnet/minecraft/world/phys/Vec3;"))
    private static Vec3 gunweaversarmament$blowbackLookDirection(LivingEntity living, Operation<Vec3> original,
                                                                 @Local(argsOnly = true) ShotProfile shotProfile) {
        return GunweavingShot.blowbackLookDirection(living, shotProfile, original.call(living));
    }

    @WrapOperation(method = "tryFire", at = @At(value = "INVOKE",
            target = "Lio/redspace/irons_artifice/data/RecoilState;addImpulse(Lnet/minecraft/world/entity/LivingEntity;JLio/redspace/irons_artifice/gun/ShotProfile;)V"))
    private static void gunweaversarmament$captureSpellShotRecoil(LivingEntity living, long now,
                                                                 ShotProfile shotProfile, Operation<Void> original) {
        GunweavingShot.captureRecoil(living, shotProfile);
        original.call(living, now, shotProfile);
    }
}
