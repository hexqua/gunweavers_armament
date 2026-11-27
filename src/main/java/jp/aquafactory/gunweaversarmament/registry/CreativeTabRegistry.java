package jp.aquafactory.gunweaversarmament.registry;

import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CreativeTabRegistry {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GunweaversArmament.MODID);

    static {
        TABS.register(GunweaversArmament.MODID, () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gunweaversarmament"))
                .icon(() -> ItemRegistry.ARCANE_ROUND_TYPE_REAGENT.get().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    output.accept(ItemRegistry.ARCANE_ROUND_TYPE_REAGENT.get());
                    output.accept(ItemRegistry.GUNWEAVING_RUNE.get());
                    output.accept(ItemRegistry.GUNWEAVING_UPGRADE_ORB.get());
                })
                .build());
    }

    private CreativeTabRegistry() {
    }
}
