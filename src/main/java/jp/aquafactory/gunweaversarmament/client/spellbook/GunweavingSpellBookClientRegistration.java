package jp.aquafactory.gunweaversarmament.client.spellbook;

import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import top.theillusivec4.curios.api.client.CuriosRendererRegistry;

@EventBusSubscriber(modid = GunweaversArmament.MODID, value = Dist.CLIENT)
public final class GunweavingSpellBookClientRegistration {
    private GunweavingSpellBookClientRegistration() {
    }

    @SubscribeEvent
    public static void registerCurioRenderers(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            CuriosRendererRegistry.register(ItemRegistry.GUNWEAVERS_FIELD_MANUAL.get(), GunweavingSpellBookCurioRenderer::new);
            CuriosRendererRegistry.register(ItemRegistry.MARSHALS_SPELL_MANUAL.get(), GunweavingSpellBookCurioRenderer::new);
        });
    }
}
