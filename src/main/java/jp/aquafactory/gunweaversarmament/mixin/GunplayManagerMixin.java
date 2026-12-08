package jp.aquafactory.gunweaversarmament.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.redspace.irons_artifice.data.ComponentType;
import io.redspace.irons_artifice.data.ReloadResult;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.data.Value;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.FireOutcome;
import io.redspace.irons_artifice.item.GunplayManager;
import jp.aquafactory.gunweaversarmament.item.armor.SpellMarshalGunEffects;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualReload;
import jp.aquafactory.gunweaversarmament.spell.GunweavingShot;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = GunplayManager.class, remap = false)
@SuppressWarnings("unused")
abstract class GunplayManagerMixin {
    @ModifyReturnValue(method = "countBullets", at = @At("RETURN"))
    private static int gunweaversarmament$countManualAmmo(int count, Player player) {
        return MarshalManualReload.addAvailable(player, count);
    }

    @WrapMethod(method = "consumeBullets")
    private static void gunweaversarmament$consumeManualAmmo(Player player, int rounds, Operation<Void> original) {
        MarshalManualReload.consume(player, rounds, amount -> original.call(player, amount));
    }

    @WrapMethod(method = "attemptFinishReload")
    private static ReloadResult gunweaversarmament$isolateNestedReload(LivingEntity living, ItemStack gun, int rounds,
                                                                     Operation<ReloadResult> original) {
        return MarshalManualReload.withoutStartSource(() -> original.call(living, gun, rounds));
    }

    @Inject(method = "tryFire", at = @At("HEAD"), cancellable = true)
    private static void gunweaversarmament$blockContinuousFireInput(LivingEntity shooter, Vec3 direction,
                                                            CallbackInfoReturnable<FireOutcome> callback) {
        SpellMarshalGunEffects.trackHeldGun(shooter);
        if (GunweavingShot.blocksContinuousFireInput(shooter)) {
            callback.setReturnValue(FireOutcome.EVENT_CANCELLED);
        }
    }

    @Inject(method = "tryFire", at = @At(value = "INVOKE",
            target = "Lio/redspace/irons_artifice/item/GunplayManager;beginFireDelay(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;IF)V"),
            cancellable = true)
    private static void gunweaversarmament$payForJointMagazineShot(LivingEntity shooter, Vec3 direction,
                                                                  CallbackInfoReturnable<FireOutcome> callback,
                                                                  @Local ShotProfile profile) {
        if (!GunweavingShot.payForJointMagazineShot(shooter, profile)) {
            callback.setReturnValue(FireOutcome.EVENT_CANCELLED);
        }
    }

    @WrapOperation(method = "fireShot", at = @At(value = "INVOKE",
            target = "Lio/redspace/irons_artifice/item/GunplayManager;getSpreadForEntity(Lio/redspace/irons_artifice/gun/ShotProfile;Lnet/minecraft/world/entity/Entity;)F"))
    private static float gunweaversarmament$resolveSpread(ShotProfile profile, Entity shooter, Operation<Float> original) {
        var spread = GunweavingShot.precisionSpread(shooter, profile);
        return spread != null ? spread : original.call(profile, shooter);
    }

    @Inject(method = "getSpreadForEntity", at = @At("HEAD"))
    private static void gunweaversarmament$trackHeldGun(ShotProfile profile, Entity shooter,
                                                       CallbackInfoReturnable<Float> callback) {
        SpellMarshalGunEffects.trackHeldGun(shooter);
    }

    @ModifyExpressionValue(method = "getSpreadForEntity", at = @At(value = "INVOKE",
            target = "Lio/redspace/irons_artifice/item/GunItem;isChargingBayonet(Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean gunweaversarmament$applyDrawToBayonetPenalty(boolean charging, ShotProfile profile, Entity shooter) {
        return charging && !SpellMarshalGunEffects.suppressDrawPenalties(shooter, profile);
    }

    @WrapOperation(method = "getSpreadForEntity", at = @At(value = "INVOKE",
            target = "Lio/redspace/irons_artifice/gun/ShotProfile;value(Lio/redspace/irons_artifice/data/ComponentType;)D"))
    private static double gunweaversarmament$applyDrawToAirPenalty(ShotProfile profile, ComponentType<Value> type,
                                                                  Operation<Double> original, @Local(argsOnly = true) Entity shooter) {
        double value = original.call(profile, type);
        return type == ShotComponents.IN_AIR_PENALTY && SpellMarshalGunEffects.suppressDrawPenalties(shooter, profile)
                ? Math.min(1.0, value) : value;
    }

    @ModifyExpressionValue(method = "getSpreadForEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/util/Mth;clamp(FFF)F"))
    private static float gunweaversarmament$applyArmorToMovementPenalty(float penalty, ShotProfile profile, Entity shooter) {
        return SpellMarshalGunEffects.suppressDrawPenalties(shooter, profile)
                || SpellMarshalGunEffects.suppressMovementPenalty(shooter) ? 0.0F : penalty;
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

    @WrapOperation(method = "applyCharacterBlowback", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private static void gunweaversarmament$applyBootsToBlowback(LivingEntity shooter, double x, double y, double z,
                                                               Operation<Void> original) {
        if (SpellMarshalGunEffects.reduceBlowback(shooter)) {
            double multiplier = SpellMarshalGunEffects.SNEAK_BLOWBACK_MULTIPLIER;
            original.call(shooter, x * multiplier, y * multiplier, z * multiplier);
        } else {
            original.call(shooter, x, y, z);
        }
    }

    @WrapOperation(method = "tryFire", at = @At(value = "INVOKE",
            target = "Lio/redspace/irons_artifice/data/RecoilState;addImpulse(Lnet/minecraft/world/entity/LivingEntity;JLio/redspace/irons_artifice/gun/ShotProfile;)V"))
    private static void gunweaversarmament$captureSpellShotRecoil(LivingEntity living, long now,
                                                                 ShotProfile shotProfile, Operation<Void> original) {
        GunweavingShot.captureRecoil(living, shotProfile);
        original.call(living, now, shotProfile);
    }
}
