package jp.aquafactory.gunweaversarmament.gametest;

import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused")
public final class DevelopmentProfileGameTests {
    private DevelopmentProfileGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void loadsDevelopmentModsForSelectedProfile(GameTestHelper helper) {
        var mods = ModList.get();
        helper.assertTrue(mods.isLoaded("jei"), "JEI is missing from the development profile");
        helper.assertTrue(mods.isLoaded("jade"), "Jade is missing from the development profile");
        helper.assertTrue(mods.isLoaded("dummmmmmy"), "MmmMmmMmmMmm is missing from the development profile");

        boolean expectJewelry = Boolean.getBoolean("gunweaversarmament.gametest.expectJewelry");
        boolean jewelryLoaded = mods.isLoaded("irons_jewelry");
        helper.assertTrue(jewelryLoaded == expectJewelry,
                "Expected Jewelry loaded: " + expectJewelry + ", actual: " + jewelryLoaded);
        helper.succeed();
    }
}
