package jp.aquafactory.gunweaversarmament.gametest;

import com.ironsspellbullet.component.ModDataComponents;
import com.ironsspellbullet.component.SpellChamberData;
import com.ironsspellbullet.event.ActiveSpellBulletManager;
import com.mojang.authlib.GameProfile;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.ReloadState;
import io.redspace.irons_artifice.menu.GunContainer;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.SpellRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused")
public final class QuickReloadGameTests {
    private static final String ASSORTIE = "artificesassortie";
    private static final int MANA = 100;

    private QuickReloadGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void quickReloadFillsAllSupportedStorage(GameTestHelper helper) {
        withPlayer(helper, player -> {
            var inventory = player.getInventory();
            var enderChest = player.getEnderChestInventory();
            var hotbarGun = gunMissing(1);
            var inventoryGun = gunMissing(2);
            var offhandGun = gunMissing(1);
            var enderGun = gunMissing(1);
            var shulker = shulker(gunMissing(1));
            var bundle = bundle(gunMissing(1));
            var nestedShulker = shulker(bundle(gunMissing(2)));
            var ammo = new ItemStack(IronsArtificeItems.BULLET.get(), 16);
            inventory.setItem(0, new ItemStack(Items.STICK));
            inventory.setItem(1, hotbarGun);
            inventory.setItem(9, inventoryGun);
            inventory.setItem(10, shulker);
            inventory.setItem(11, bundle);
            inventory.setItem(12, ammo);
            player.setItemInHand(InteractionHand.OFF_HAND, offhandGun);
            enderChest.setItem(0, enderGun);
            enderChest.setItem(1, nestedShulker);
            ReloadState.start(offhandGun, 40, 1, 1, null);

            helper.assertTrue(start(player), "Quick Reload must allow a non-gun main hand");
            tickMagic(player);

            assertFull(helper, hotbarGun, "hotbar");
            assertFull(helper, inventoryGun, "main inventory");
            assertFull(helper, offhandGun, "offhand");
            assertFull(helper, enderGun, "Ender Chest");
            assertFull(helper, shulkerContents(shulker).getStackInSlot(2), "shulker box");
            assertFull(helper, bundleContents(bundle).getItemUnsafe(0), "bundle");
            var nestedBundle = shulkerContents(nestedShulker).getStackInSlot(2);
            assertFull(helper, bundleContents(nestedBundle).getItemUnsafe(0), "nested Ender Chest storage");
            helper.assertTrue(!GunItem.isReloading(offhandGun)
                            && inventory.getItem(12).is(IronsArtificeItems.BULLET)
                            && inventory.getItem(12).getCount() == 16,
                    "Quick Reload must clear active reload without consuming ammo");
            helper.assertTrue(shulkerContents(shulker).getStackInSlot(0).is(Items.PAPER)
                            && shulkerContents(shulker).getStackInSlot(1).isEmpty(),
                    "Quick Reload must preserve shulker slot positions");
            assertMessage(helper, player, "item.irons_artifice.cowboy_hat.ability.gain_ammo", ChatFormatting.LIGHT_PURPLE);
            var translation = (TranslatableContents) player.actionBar.getContents();
            helper.assertTrue(player.actionBarMessages == 1 && Integer.valueOf(9).equals(translation.getArgs()[0]),
                    "Quick Reload must report 9 added rounds exactly once");
            var data = MagicData.getPlayerMagicData(player);
            helper.assertTrue(!data.isCasting() && data.getMana() == 0
                            && data.getPlayerCooldowns().isOnCooldown(SpellRegistry.QUICK_RELOAD.get()),
                    "Quick Reload must spend 100 mana and apply cooldown");
        });
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void quickReloadRejectsWhenNoGunNeedsAmmo(GameTestHelper helper) {
        withPlayer(helper, player -> {
            assertRejected(helper, player);
            var fullGun = gunMissing(0);
            var bundle = bundle(fullGun);
            var before = bundle.copy();
            player.getEnderChestInventory().setItem(0, bundle);
            assertRejected(helper, player);
            helper.assertTrue(ItemStack.matches(before, player.getEnderChestInventory().getItem(0)),
                    "Rejected Quick Reload must preserve the bundle and its full gun");
        });
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void quickReloadCancelsWhenTargetIsRemovedBeforeCompletion(GameTestHelper helper) {
        withPlayer(helper, player -> {
            var enderChest = player.getEnderChestInventory();
            var gun = gunMissing(1);
            var before = gun.copy();
            enderChest.setItem(0, gun);
            helper.assertTrue(start(player), "Quick Reload must accept an unloaded gun in the Ender Chest");
            var removed = enderChest.removeItem(0, 1);
            tickMagic(player);
            assertMessage(helper, player, "ui.gunweaversarmament.no_reloadable_firearm", ChatFormatting.RED);
            assertNoCastCost(helper, player);
            helper.assertTrue(ItemStack.matches(before, removed),
                    "Quick Reload must leave a removed gun unchanged");
        });
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void quickReloadLeavesAssortieReserveUntouched(GameTestHelper helper) {
        if (ModList.get().isLoaded(ASSORTIE)) {
            withPlayer(helper, player -> {
                var gun = new ItemStack(BuiltInRegistries.ITEM.get(assortie("echowork_long_gun")));
                GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(0));
                var modifier = new ItemStack(BuiltInRegistries.ITEM.get(assortie("enchanted_magazine_modifier")));
                var reserve = reserveComponent();
                modifier.set(reserve, 2);
                new GunContainer(gun).setItem(0, modifier);
                player.getInventory().setItem(9, gun);

                helper.assertTrue(start(player), "Quick Reload must accept an Assortie gun with an empty normal magazine");
                tickMagic(player);
                assertFull(helper, gun, "Assortie long gun");
                helper.assertTrue(new GunContainer(gun).getItem(0).getOrDefault(reserve, 0) == 2,
                        "Quick Reload must leave Assortie reserve rounds untouched");
            });
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void quickReloadSkipsGunsLoadedWithSpecialAmmo(GameTestHelper helper) {
        if (ModList.get().isLoaded("irons_spell_bullet")) {
            withPlayer(helper, player -> SpellbulletTests.verifyMixedGuns(helper, player));
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void quickReloadReportsWhenOnlySpecialAmmoGunsNeedAmmo(GameTestHelper helper) {
        if (ModList.get().isLoaded("irons_spell_bullet")) {
            withPlayer(helper, player -> SpellbulletTests.verifyBlockedCast(helper, player));
        }
        helper.succeed();
    }

    private static ItemStack gunMissing(int missing) {
        var gunItem = IronsArtificeItems.BLUNDERBUSS.get();
        var gun = new ItemStack(gunItem);
        GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(gunItem.magazineCapacity() - missing));
        return gun;
    }

    private static ItemStack shulker(ItemStack item) {
        var shulker = new ItemStack(Items.SHULKER_BOX);
        shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(
                List.of(new ItemStack(Items.PAPER), ItemStack.EMPTY, item)));
        return shulker;
    }

    private static ItemStack bundle(ItemStack item) {
        var bundle = new ItemStack(Items.BUNDLE);
        bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(List.of(item)));
        return bundle;
    }

    private static ItemContainerContents shulkerContents(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
    }

    private static BundleContents bundleContents(ItemStack stack) {
        return stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY);
    }

    private static void assertFull(GameTestHelper helper, ItemStack stack, String location) {
        helper.assertTrue(stack.getItem() instanceof GunItem gun
                        && GunItem.getMagazine(stack).count() == gun.magazineCapacity(),
                "Expected a full magazine at " + location + ", got " + GunItem.getMagazine(stack).count());
    }

    private static void assertRejected(GameTestHelper helper, TestPlayer player) {
        player.actionBar = null;
        helper.assertTrue(!start(player), "Quick Reload must reject a cast without a gun that needs ammo");
        assertMessage(helper, player, "ui.gunweaversarmament.no_reloadable_firearm", ChatFormatting.RED);
        assertNoCastCost(helper, player);
    }

    private static void assertNoCastCost(GameTestHelper helper, TestPlayer player) {
        var data = MagicData.getPlayerMagicData(player);
        helper.assertTrue(!data.isCasting() && data.getMana() == MANA
                        && !data.getPlayerCooldowns().isOnCooldown(SpellRegistry.QUICK_RELOAD.get()),
                "Rejected Quick Reload must preserve mana and cooldown");
    }

    private static void assertMessage(GameTestHelper helper, TestPlayer player, String key, ChatFormatting color) {
        helper.assertTrue(player.actionBar != null
                        && player.actionBar.getContents() instanceof TranslatableContents translation
                        && translation.getKey().equals(key)
                        && TextColor.fromLegacyFormat(color).equals(player.actionBar.getStyle().getColor()),
                "Expected Quick Reload action bar message " + key);
    }

    private static boolean start(ServerPlayer player) {
        return SpellRegistry.QUICK_RELOAD.get().attemptInitiateCast(
                ItemStack.EMPTY, 1, player.level(), player, CastSource.SPELLBOOK, true, "spellbook");
    }

    private static void tickMagic(ServerPlayer player) {
        NeoForge.EVENT_BUS.post(new LevelTickEvent.Pre(() -> true, player.level()));
    }

    private static void withPlayer(GameTestHelper helper, Consumer<TestPlayer> verify) {
        var level = helper.getLevel();
        var player = new TestPlayer(level);
        var position = helper.absolutePos(new BlockPos(1, 2, 1));
        player.moveTo(position.getX() + 0.5, position.getY(), position.getZ() + 0.5, 0, 0);
        level.addNewPlayer(player);
        try {
            var data = MagicData.getPlayerMagicData(player);
            data.setServerPlayer(player);
            data.setMana(MANA);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.MANA_REGEN)).setBaseValue(0);
            verify.accept(player);
        } finally {
            player.discard();
        }
    }

    private static ResourceLocation assortie(String path) {
        return ResourceLocation.fromNamespaceAndPath(ASSORTIE, path);
    }

    @SuppressWarnings("unchecked")
    private static DataComponentType<Integer> reserveComponent() {
        return (DataComponentType<Integer>) BuiltInRegistries.DATA_COMPONENT_TYPE.get(assortie("enchanted_magazine_ammo"));
    }

    private static final class SpellbulletTests {
        private static final String BLOCKED_MESSAGE = "ui.gunweaversarmament.no_reloadable_only_spellbullet";

        private static void verifyMixedGuns(GameTestHelper helper, TestPlayer player) {
            var specialGun = gunMissing(1);
            loadSpecialAmmo(specialGun);
            ReloadState.start(specialGun, 40, 1, 1, null);
            var before = specialGun.copy();
            player.setItemInHand(InteractionHand.OFF_HAND, specialGun);

            var normalGun = gunMissing(1);
            normalGun.set(ModDataComponents.LOADED_SPELLS.get(),
                    new SpellChamberData(List.of(SpellChamberData.SpellSlotEntry.EMPTY)));
            var enderChest = player.getEnderChestInventory();
            enderChest.setItem(0, shulker(bundle(normalGun)));
            ActiveSpellBulletManager.setSelectedSpell(player.getUUID(), specialSpellId());
            try {
                helper.assertTrue(start(player), "Quick Reload must accept a normal gun while special ammo is selected");
                tickMagic(player);
            } finally {
                ActiveSpellBulletManager.clear(player.getUUID());
            }

            var nestedBundle = shulkerContents(enderChest.getItem(0)).getStackInSlot(2);
            assertFull(helper, bundleContents(nestedBundle).getItemUnsafe(0), "normal gun in nested Ender Chest storage");
            helper.assertTrue(ItemStack.matches(before, player.getOffhandItem()),
                    "Quick Reload must preserve the special gun's magazine, chamber and active reload");
            assertMessage(helper, player, "item.irons_artifice.cowboy_hat.ability.gain_ammo", ChatFormatting.LIGHT_PURPLE);
            var translation = (TranslatableContents) player.actionBar.getContents();
            helper.assertTrue(player.actionBarMessages == 1 && Integer.valueOf(1).equals(translation.getArgs()[0]),
                    "Quick Reload must report only the round added to the normal gun");
        }

        private static void verifyBlockedCast(GameTestHelper helper, TestPlayer player) {
            var gun = gunMissing(1);
            loadSpecialAmmo(gun);
            var storedGun = shulker(bundle(gun));
            var enderChest = player.getEnderChestInventory();
            enderChest.setItem(0, storedGun);
            var before = storedGun.copy();

            helper.assertTrue(!start(player), "Quick Reload must reject a cast when only a special gun needs ammo");
            assertMessage(helper, player, BLOCKED_MESSAGE, ChatFormatting.RED);
            assertNoCastCost(helper, player);

            var target = gunMissing(1);
            player.getInventory().setItem(9, target);
            helper.assertTrue(start(player), "Quick Reload must accept a cast while a normal gun needs ammo");
            loadSpecialAmmo(target);
            var targetBefore = target.copy();
            player.actionBar = null;
            tickMagic(player);

            assertMessage(helper, player, BLOCKED_MESSAGE, ChatFormatting.RED);
            assertNoCastCost(helper, player);
            helper.assertTrue(ItemStack.matches(before, enderChest.getItem(0)) && ItemStack.matches(targetBefore, target),
                    "The rejected and canceled casts must preserve both special guns");
        }

        private static void loadSpecialAmmo(ItemStack gun) {
            gun.set(ModDataComponents.LOADED_SPELLS.get(),
                    new SpellChamberData(List.of(new SpellChamberData.SpellSlotEntry(specialSpellId(), 1))));
        }

        private static String specialSpellId() {
            return io.redspace.ironsspellbooks.api.registry.SpellRegistry.FIREBALL_SPELL.get().getSpellResource().toString();
        }
    }

    private static final class TestPlayer extends FakePlayer {
        private Component actionBar;
        private int actionBarMessages;

        private TestPlayer(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "quick-reload-test"));
        }

        @Override
        public void displayClientMessage(@NotNull Component message, boolean overlay) {
            if (overlay) {
                actionBar = message;
                actionBarMessages++;
            }
        }
    }
}
