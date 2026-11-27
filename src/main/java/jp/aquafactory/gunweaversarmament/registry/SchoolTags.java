package jp.aquafactory.gunweaversarmament.registry;

import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.item.Item;

public final class SchoolTags {
    public static final TagKey<Item> GUNWEAVING_FOCUS = ItemTags.create(
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "gunweaving_focus"));
    public static final TagKey<DamageType> GUNWEAVING_MAGIC = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "gunweaving_magic"));

    private SchoolTags() {
    }
}
