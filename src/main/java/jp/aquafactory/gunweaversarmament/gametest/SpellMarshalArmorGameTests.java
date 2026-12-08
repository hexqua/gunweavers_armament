package jp.aquafactory.gunweaversarmament.gametest;

import io.redspace.irons_artifice.damage.DamageSources;
import io.redspace.irons_artifice.data.ReloadResult;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.FireDelayState;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.menu.GunContainer;
import io.redspace.irons_artifice.registry.IronsArtificeEntities;
import io.redspace.irons_artifice.registry.IronsArtificeItems;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.registries.EntityRegistry;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmithingRecipeInput;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static io.redspace.ironsspellbooks.registries.ItemRegistry.ARCANE_ESSENCE;
import static io.redspace.ironsspellbooks.registries.ItemRegistry.WIZARD_BOOTS;
import static io.redspace.ironsspellbooks.registries.ItemRegistry.WIZARD_CHESTPLATE;
import static io.redspace.ironsspellbooks.registries.ItemRegistry.WIZARD_HELMET;
import static io.redspace.ironsspellbooks.registries.ItemRegistry.WIZARD_LEGGINGS;

@GameTestHolder(GunweaversArmament.MODID)
@PrefixGameTestTemplate(false)
@SuppressWarnings("unused")
public final class SpellMarshalArmorGameTests {
    private static final String HEAVY_ARTILLERY = "artifice_heavy_artillery";
    private static final double EPSILON = 0.00001;

    private SpellMarshalArmorGameTests() {
    }

    @GameTest(template = "gametest/basic_floor")
    public static void spellMarshalArmorUsesSchoolRecipes(GameTestHelper helper) {
        assertArmorRecipes(helper, WIZARD_HELMET.get(), IronsArtificeItems.COWBOY_HAT.get(), ItemRegistry.SPELL_MARSHAL_ARMOR_HAT.get());
        assertArmorRecipes(helper, WIZARD_HELMET.get(), IronsArtificeItems.TRICORNE_HAT.get(), ItemRegistry.SPELL_MARSHAL_TRICORNE_HAT.get());
        assertArmorRecipes(helper, WIZARD_CHESTPLATE.get(), ARCANE_ESSENCE.get(), ItemRegistry.SPELL_MARSHAL_ARMOR_COAT.get());
        assertArmorRecipes(helper, WIZARD_LEGGINGS.get(), ARCANE_ESSENCE.get(), ItemRegistry.SPELL_MARSHAL_ARMOR_LEGGINGS.get());
        assertArmorRecipes(helper, WIZARD_BOOTS.get(), ARCANE_ESSENCE.get(), ItemRegistry.SPELL_MARSHAL_ARMOR_BOOTS.get());
        helper.succeed();
    }

    private static void assertArmorRecipes(GameTestHelper helper, Item wizardArmor, Item addition, Item expected) {
        var level = helper.getLevel();
        var rune = new ItemStack(ItemRegistry.GUNWEAVING_RUNE.get());
        var base = new ItemStack(wizardArmor);
        base.setDamageValue(7);
        var reagent = new ItemStack(addition);
        if (reagent.isDamageableItem()) {
            reagent.set(DataComponents.CUSTOM_NAME, Component.literal("Reagent hat"));
        }
        var crafting = CraftingInput.of(3, 1, List.of(base, rune, reagent));
        var smithing = new SmithingRecipeInput(rune, base, reagent);
        var craftingResult = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, crafting, level)
                .orElseThrow().value().assemble(crafting, level.registryAccess());
        var smithingResult = level.getRecipeManager().getRecipeFor(RecipeType.SMITHING, smithing, level)
                .orElseThrow().value().assemble(smithing, level.registryAccess());
        helper.assertTrue(craftingResult.is(expected) && smithingResult.is(expected)
                        && craftingResult.getDamageValue() == 0 && smithingResult.getDamageValue() == 7
                        && !smithingResult.has(DataComponents.CUSTOM_NAME),
                "Armor recipes must preserve only the smithing base's damage and discard the reagent hat's name");
        if (expected == ItemRegistry.SPELL_MARSHAL_ARMOR_COAT.get()) {
            for (var result : List.of(craftingResult, smithingResult)) {
                var spells = ISpellContainer.get(result);
                helper.assertTrue(spells != null && spells.getMaxSpellCount() == 1 && spells.mustEquip() && spells.isSpellWheel(),
                        "The coat must supply one equipped spell-wheel slot from either recipe");
            }
        }
    }

    @GameTest(template = "gametest/basic_floor")
    public static void spellMarshalHatsUseArtificeEffects(GameTestHelper helper) {
        var gunItem = IronsArtificeItems.CLOCKWORK_RIFLE.get();
        verifyHats(helper, new ItemStack(gunItem), gunItem.magazineCapacity());
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void spellMarshalHatsUseHeavyArtilleryCapacity(GameTestHelper helper) {
        if (!ModList.get().isLoaded(HEAVY_ARTILLERY)) {
            helper.succeed();
            return;
        }
        var gun = new ItemStack(heavyItem("gunsteel_gatling"));
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        player.getAbilities().instabuild = true;
        int originalCapacity = reloadToCapacity(helper, player, gun);
        new GunContainer(gun).setItem(0, new ItemStack(heavyItem("drum_magazine_modifier")));
        int expandedCapacity = reloadToCapacity(helper, player, gun);
        helper.assertTrue(expandedCapacity > originalCapacity && expandedCapacity > ((GunItem) gun.getItem()).magazineCapacity(),
                "Heavy Artillery capacity must grow: original " + originalCapacity + ", expanded " + expandedCapacity);
        verifyHats(helper, gun, expandedCapacity);
        helper.succeed();
    }

    private static Item heavyItem(String path) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.fromNamespaceAndPath(HEAVY_ARTILLERY, path)).orElseThrow();
    }

    private static int reloadToCapacity(GameTestHelper helper, Player player, ItemStack gun) {
        setRounds(gun, 0);
        var result = GunplayManager.attemptFinishReload(player, gun, 0);
        helper.assertTrue(result == ReloadResult.FINISHED_RELOAD, "Expected to refill magazine, got " + result);
        return GunItem.getMagazine(gun).count();
    }

    private static void verifyHats(GameTestHelper helper, ItemStack gun, int capacity) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemSlot(EquipmentSlot.MAINHAND, gun);
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ItemRegistry.SPELL_MARSHAL_ARMOR_HAT.get()));
        setRounds(gun, capacity - 1);
        bulletKill(helper, player);
        helper.assertTrue(GunItem.getMagazine(gun).count() == capacity
                        && player.getCooldowns().isOnCooldown(ItemRegistry.SPELL_MARSHAL_ARMOR_HAT.get()),
                "A bullet kill must fill the magazine without reserve ammunition and start the hat's cooldown");
        setRounds(gun, capacity - 1);
        bulletKill(helper, player);
        helper.assertTrue(GunItem.getMagazine(gun).count() == capacity - 1,
                "A second kill during cooldown must leave ammunition unchanged");

        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(ItemRegistry.SPELL_MARSHAL_TRICORNE_HAT.get()));
        var gunProfile = ((GunItem) gun.getItem()).getGun();
        double ordinaryDamage = GunplayManager.compose(player, gunProfile, gun).value(ShotComponents.DAMAGE);
        setRounds(gun, capacity);
        double fullDamage = GunplayManager.compose(player, gunProfile, gun).value(ShotComponents.DAMAGE);
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        double bareDamage = GunplayManager.compose(player, gunProfile, gun).value(ShotComponents.DAMAGE);
        helper.assertTrue(Math.abs(ordinaryDamage - bareDamage) < EPSILON && Math.abs(fullDamage - bareDamage * 1.25) < EPSILON,
                "The tricorne must multiply damage by 1.25 only at the effective full capacity");
    }

    private static void bulletKill(GameTestHelper helper, Player shooter) {
        var target = helper.spawn(EntityType.PIG, new BlockPos(2, 2, 2));
        var bullet = helper.spawn(IronsArtificeEntities.BULLET.get(), new BlockPos(2, 3, 2));
        try {
            helper.assertTrue(target.hurt(DamageSources.bullet(helper.getLevel(), bullet, shooter), 100) && target.isDeadOrDying(),
                    "A lethal bullet hit must reach the death handler");
        } finally {
            bullet.discard();
            target.discard();
        }
    }

    @GameTest(template = "gametest/basic_floor")
    public static void spellMarshalCoatUsesMountGroundState(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var rifle = IronsArtificeItems.CLOCKWORK_RIFLE.get();
        var profile = GunplayManager.compose(player, rifle.getGun(), new ItemStack(rifle));
        player.setPose(Pose.CROUCHING);
        setRiderMotion(player, true, 0);
        float crouchingSpread = GunplayManager.getSpreadForEntity(profile, player);
        float airMultiplier = (float) profile.value(ShotComponents.IN_AIR_PENALTY);
        helper.assertTrue(crouchingSpread > 0 && airMultiplier > 1,
                "The rifle must have nonzero crouching spread and an airborne penalty");
        player.setPose(Pose.STANDING);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ItemRegistry.SPELL_MARSHAL_ARMOR_COAT.get()));
        for (var type : List.of(EntityType.HORSE, EntityType.DONKEY, EntityType.LLAMA, EntityRegistry.SPECTRAL_STEED.get())) {
            var mount = helper.spawn(type, new BlockPos(2, 2, 2));
            try {
                helper.assertTrue(player.startRiding(mount, true), "Expected to mount " + type);
                mount.setOnGround(true);
                setRiderMotion(player, false, 1);
                assertSpread(helper, player, profile, crouchingSpread, "Grounded mount must override airborne rider: " + type);

                mount.setOnGround(false);
                setRiderMotion(player, true, 1);
                assertSpread(helper, player, profile, crouchingSpread * airMultiplier,
                        "Airborne mount must retain only the airborne penalty: " + type);
            } finally {
                player.stopRiding();
                mount.discard();
            }
        }
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void spellMarshalCoatRequiresEligibleMount(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var rifle = IronsArtificeItems.CLOCKWORK_RIFLE.get();
        var gun = new ItemStack(rifle);
        var secondGun = gun.copy();
        player.getInventory().setItem(0, gun);
        player.getInventory().setItem(1, secondGun);
        var profile = GunplayManager.compose(player, rifle.getGun(), gun);
        setRiderMotion(player, false, 1);
        float ordinarySpread = GunplayManager.getSpreadForEntity(profile, player);

        var horse = helper.spawn(EntityType.HORSE, new BlockPos(2, 2, 2));
        var mule = helper.spawn(EntityType.MULE, new BlockPos(3, 2, 2));
        try {
            helper.assertTrue(player.startRiding(horse, true), "Expected to mount the horse");
            horse.setOnGround(true);
            setRiderMotion(player, false, 1);
            assertSpread(helper, player, profile, ordinarySpread, "An eligible mount requires the coat");

            player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(ItemRegistry.SPELL_MARSHAL_ARMOR_COAT.get()));
            helper.assertTrue(GunplayManager.getSpreadForEntity(profile, player) < ordinarySpread,
                    "The coat must improve spread immediately when equipped on an eligible mount");
            player.stopRiding();
            setRiderMotion(player, false, 1);
            assertSpread(helper, player, profile, ordinarySpread, "Dismounting must immediately end the coat effect");

            player.getInventory().selected = 1;
            var switchedProfile = GunplayManager.compose(player, rifle.getGun(), secondGun);
            assertSpread(helper, player, switchedProfile, ordinarySpread, "Switching guns on foot must not improve spread");

            helper.assertTrue(player.startRiding(mule, true), "Expected to mount the mule");
            mule.setOnGround(true);
            setRiderMotion(player, false, 1);
            assertSpread(helper, player, switchedProfile, ordinarySpread, "Mules are outside the default tag");
        } finally {
            player.stopRiding();
            horse.discard();
            mule.discard();
        }
        helper.succeed();
    }

    private static void setRiderMotion(Player player, boolean onGround, double distance) {
        player.setOnGround(onGround);
        player.xOld = player.getX() - distance;
        player.yOld = player.getY();
        player.zOld = player.getZ();
    }

    private static void assertSpread(GameTestHelper helper, Player player, ShotProfile profile, float expected, String scenario) {
        float spread = GunplayManager.getSpreadForEntity(profile, player);
        helper.assertTrue(Math.abs(spread - expected) < EPSILON, scenario + ": expected " + expected + ", got " + spread);
    }

    @GameTest(template = "gametest/basic_floor")
    public static void spellMarshalLeggingsRequireGroundAndSneak(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var gunItem = IronsArtificeItems.MUSKET.get();
        var profile = GunplayManager.compose(player, gunItem.getGun(), new ItemStack(gunItem));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(ItemRegistry.SPELL_MARSHAL_ARMOR_LEGGINGS.get()));
        player.setShiftKeyDown(true);
        player.setOnGround(true);
        player.xOld = player.getX() - 1;
        float moving = GunplayManager.getSpreadForEntity(profile, player);
        player.xOld = player.getX();
        float stationary = GunplayManager.getSpreadForEntity(profile, player);
        helper.assertTrue(Math.abs(moving - stationary) < EPSILON, "Grounded sneaking must remove the movement penalty");
        player.xOld = player.getX() - 1;
        player.setOnGround(false);
        helper.assertTrue(GunplayManager.getSpreadForEntity(profile, player) > stationary, "Airborne movement must penalize spread");
        player.setOnGround(true);
        player.setShiftKeyDown(false);
        helper.assertTrue(GunplayManager.getSpreadForEntity(profile, player) > stationary, "Walking must penalize spread");
        helper.succeed();
    }

    @GameTest(template = "gametest/basic_floor")
    public static void spellMarshalBootsScaleFinalPush(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var gunItem = IronsArtificeItems.BLUNDERBUSS.get();
        var gun = new ItemStack(gunItem);
        setRounds(gun, 2);
        player.setItemSlot(EquipmentSlot.MAINHAND, gun);
        player.setShiftKeyDown(true);
        Vec3 aim = new Vec3(0, 0, 1);
        fireAndDiscardBullets(helper, player, aim);
        Vec3 ordinary = player.getDeltaMovement();
        player.setDeltaMovement(Vec3.ZERO);
        FireDelayState.clear(player);
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(ItemRegistry.SPELL_MARSHAL_ARMOR_BOOTS.get()));
        fireAndDiscardBullets(helper, player, aim);
        helper.assertTrue(ordinary.lengthSqr() > EPSILON && player.getDeltaMovement().distanceToSqr(ordinary.scale(0.25)) < EPSILON,
                "Sneaking with boots must scale the entire push, including the fixed upward component");
        helper.succeed();
    }

    private static void setRounds(ItemStack gun, int rounds) {
        GunItem.setMagazine(gun, GunItem.getMagazine(gun).with(rounds));
    }

    private static void fireAndDiscardBullets(GameTestHelper helper, Player player, Vec3 aim) {
        var pos = helper.absolutePos(new BlockPos(1, 2, 1));
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        try {
            helper.assertTrue(GunplayManager.tryFire(player, aim).fired(), "Expected an ordinary shot to fire");
        } finally {
            helper.getLevel().getEntitiesOfClass(Bullet.class, player.getBoundingBox().inflate(4),
                    bullet -> bullet.getOwner() == player).forEach(Bullet::discard);
        }
    }
}
