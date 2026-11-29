package jp.aquafactory.gunweaversarmament.mixin.compat;

import jp.aquafactory.gunweaversarmament.compat.AssortieReserveAmmo;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

public final class AssortieReserveMixinPlugin implements IMixinConfigPlugin {
    @Override
    public List<String> getMixins() {
        // 対応版を検出してから Mixin のクラス情報を読み込ませる。
        var mods = FMLLoader.getLoadingModList();
        var file = mods == null ? null : mods.getModFileById(AssortieReserveAmmo.MOD_ID);
        boolean supported = file != null && file.getMods().stream()
                .anyMatch(mod -> mod.getModId().equals(AssortieReserveAmmo.MOD_ID)
                        && mod.getVersion().toString().equals(AssortieReserveAmmo.SUPPORTED_VERSION));
        return supported ? List.of("EnchantedMagazineInvoker") : List.of();
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) { return true; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public void preApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
}
