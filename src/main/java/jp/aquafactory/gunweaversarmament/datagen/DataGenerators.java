package jp.aquafactory.gunweaversarmament.datagen;

import io.redspace.ironsspellbooks.registries.UpgradeOrbTypeRegistry;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.MagicRegistry;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.util.Set;

public final class DataGenerators {
    private DataGenerators() {
    }

    public static void gatherData(GatherDataEvent event) {
        var generator = event.getGenerator();
        var output = generator.getPackOutput();
        var lookup = event.getLookupProvider();
        var existingFiles = event.getExistingFileHelper();
        var magicData = new DatapackBuiltinEntriesProvider(output, lookup, new RegistrySetBuilder()
                .add(Registries.DAMAGE_TYPE, MagicRegistry::bootstrapDamageTypes)
                .add(UpgradeOrbTypeRegistry.UPGRADE_ORB_REGISTRY_KEY, MagicRegistry::bootstrapUpgradeOrbTypes),
                Set.of(GunweaversArmament.MODID));
        generator.addProvider(event.includeServer(), magicData);
        generator.addProvider(event.includeServer(), new GunweavingItemTags(output, lookup, existingFiles));
        generator.addProvider(event.includeServer(), new GunweavingDamageTypeTags(output, magicData.getRegistryProvider(), existingFiles));
        generator.addProvider(event.includeServer(), new GunweavingEntityTypeTags(output, lookup, existingFiles));
        generator.addProvider(event.includeServer(), new GunweavingRecipes(output, lookup));
        generator.addProvider(event.includeClient(), new GunweavingItemModels(output, existingFiles));
        generator.addProvider(event.includeClient(), new SoundDataProvider(output, existingFiles));
        if (event.includeServer() && ModList.get().isLoaded("irons_jewelry")) {
            generator.addProvider(true, new JewelryMaterials(output, lookup));
        }
    }
}
