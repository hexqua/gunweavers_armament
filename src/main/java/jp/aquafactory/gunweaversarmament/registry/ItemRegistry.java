package jp.aquafactory.gunweaversarmament.registry;

import io.redspace.ironsspellbooks.item.UpgradeOrbItem;
import io.redspace.ironsspellbooks.registries.ComponentRegistry;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ItemRegistry {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(GunweaversArmament.MODID);
    public static final DeferredItem<Item> ARCANE_ROUND_TYPE_REAGENT = ITEMS.registerSimpleItem("arcane_round_type_reagent");
    public static final DeferredItem<Item> GUNWEAVING_RUNE = ITEMS.registerSimpleItem("gunweaving_rune");
    public static final DeferredItem<UpgradeOrbItem> GUNWEAVING_UPGRADE_ORB = ITEMS.registerItem("gunweaving_upgrade_orb",
            properties -> new UpgradeOrbItem(properties.rarity(Rarity.UNCOMMON).fireResistant()
                    .component(ComponentRegistry.UPGRADE_ORB_TYPE, MagicRegistry.GUNWEAVING_POWER)));

    private ItemRegistry() {
    }
}
