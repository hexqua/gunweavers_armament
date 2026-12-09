package jp.aquafactory.gunweaversarmament.registry;

import io.redspace.ironsspellbooks.item.UpgradeOrbItem;
import io.redspace.ironsspellbooks.registries.ComponentRegistry;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.item.GunweaversBatonItem;
import jp.aquafactory.gunweaversarmament.item.armor.SpellMarshalArmorItem;
import jp.aquafactory.gunweaversarmament.item.spellbook.GunweavingSpellBookItem;
import net.minecraft.world.item.ArmorItem;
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

    public static final DeferredItem<SpellMarshalArmorItem> SPELL_MARSHAL_ARMOR_HAT =
            registerMarshalArmor("spell_marshal_armor_hat", ArmorItem.Type.HELMET);
    public static final DeferredItem<SpellMarshalArmorItem> SPELL_MARSHAL_TRICORNE_HAT =
            registerMarshalArmor("spell_marshal_tricorne_hat", ArmorItem.Type.HELMET);
    public static final DeferredItem<SpellMarshalArmorItem> SPELL_MARSHAL_ARMOR_COAT =
            registerMarshalArmor("spell_marshal_armor_coat", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<SpellMarshalArmorItem> SPELL_MARSHAL_ARMOR_LEGGINGS =
            registerMarshalArmor("spell_marshal_armor_leggings", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<SpellMarshalArmorItem> SPELL_MARSHAL_ARMOR_BOOTS =
            registerMarshalArmor("spell_marshal_armor_boots", ArmorItem.Type.BOOTS);

    public static final DeferredItem<GunweavingSpellBookItem> GUNWEAVERS_FIELD_MANUAL =
            ITEMS.registerItem("gunweavers_field_manual", GunweavingSpellBookItem::new);
    public static final DeferredItem<GunweavingSpellBookItem> MARSHALS_SPELL_MANUAL =
            ITEMS.registerItem("marshals_spell_manual", GunweavingSpellBookItem::new);
    public static final DeferredItem<GunweaversBatonItem> GUNWEAVERS_BATON =
            ITEMS.registerItem("gunweavers_baton", GunweaversBatonItem::new);

    private static DeferredItem<SpellMarshalArmorItem> registerMarshalArmor(String name, ArmorItem.Type type) {
        return ITEMS.registerItem(name, properties -> new SpellMarshalArmorItem(type, properties));
    }

    private ItemRegistry() {
    }
}
