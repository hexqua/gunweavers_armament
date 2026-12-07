package jp.aquafactory.gunweaversarmament.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import io.redspace.irons_artifice.client.gui.AmmoCountHudOverlay;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualAmmo;
import jp.aquafactory.gunweaversarmament.item.spellbook.MarshalManualReload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FastColor;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(value = AmmoCountHudOverlay.class, remap = false)
abstract class ManualAmmoHudMixin {
    @WrapOperation(method = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
            at = @At(value = "INVOKE",
                    target = "Lio/redspace/irons_artifice/item/GunplayManager;countBullets(Lnet/minecraft/world/entity/player/Player;)I"),
            require = 0, allow = 1)
    private static int gunweaversarmament$countManualAmmo(Player player, Operation<Integer> original,
                                                         @Share("manualAmmo") LocalRef<MarshalManualReload.HudAmmo> ammo) {
        var count = MarshalManualReload.countForHud(player, () -> original.call(player));
        ammo.set(count);
        return count.displayedRounds();
    }

    // 所持弾の位置を決める分岐から先の描画だけを対象にし、他 MOD が選んだ色を受け取る。
    @WrapOperation(method = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/DeltaTracker;)V",
            slice = @Slice(from = @At(value = "INVOKE:ONE",
                    target = "Lio/redspace/irons_artifice/config/ClientConfig$Anchor;isCenter()Z")),
            at = @At(value = "INVOKE",
                    target = "Lio/redspace/irons_artifice/client/gui/AmmoCountHudOverlay;drawScaledText(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/client/gui/Font;Ljava/lang/String;FFFIZ)V"),
            require = 0, allow = 1)
    private static void gunweaversarmament$drawManualAmmo(GuiGraphics graphics, Font font, String text, float x,
                                                         float y, float scale, int color, boolean shadow,
                                                         Operation<Void> original,
                                                         @Share("manualAmmo") LocalRef<MarshalManualReload.HudAmmo> ammo) {
        original.call(graphics, font, text, x, y, scale, gunweaversarmament$colorManualAmmo(color, ammo.get()), shadow);
    }

    @Unique
    private static int gunweaversarmament$colorManualAmmo(int baseColor, MarshalManualReload.HudAmmo ammo) {
        if (ammo == null || ammo.physicalRounds() < 0 || ammo.bookRounds() == 0) {
            return baseColor;
        }
        int alpha = FastColor.ARGB32.alpha(baseColor);
        if (ammo.prioritizeManual()) {
            // 最初の1発は、残りの増分の3発分だけ水色に近づける。
            float blend = (ammo.bookRounds() + 2.0F) / (MarshalManualAmmo.capacity() + 2.0F);
            return FastColor.ARGB32.lerp(blend, baseColor, FastColor.ARGB32.color(alpha, 0x82DFDF));
        }
        //noinspection DataFlowIssue
        return ammo.physicalRounds() == 0
                ? FastColor.ARGB32.color(alpha, ChatFormatting.YELLOW.getColor()) : baseColor;
    }
}
