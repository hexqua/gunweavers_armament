package jp.aquafactory.gunweaversarmament.mixin.client;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import io.redspace.irons_artifice.client.InputHandler;
import io.redspace.irons_artifice.gun.ShotProfile;
import jp.aquafactory.gunweaversarmament.client.GunShotClient;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = InputHandler.class, remap = false)
@SuppressWarnings("unused")
abstract class InputHandlerMixin {
    @WrapWithCondition(method = "handleFireInput", at = @At(value = "INVOKE",
            target = "Lio/redspace/irons_artifice/client/InputHandler;tryFire(Lio/redspace/irons_artifice/gun/ShotProfile;Lnet/minecraft/client/player/LocalPlayer;)V"))
    private static boolean gunweaversarmament$allowFireInput(ShotProfile profile, LocalPlayer player) {
        return !GunShotClient.blocksContinuousFireInput();
    }
}
