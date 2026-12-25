package jp.aquafactory.gunweaversarmament.spell.quickreload;

import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.item.ReloadState;
import io.redspace.irons_artifice.registry.IronsArtificeSounds;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.Utils;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import jp.aquafactory.gunweaversarmament.compat.SpellbulletChamber;
import jp.aquafactory.gunweaversarmament.registry.GunweavingSchoolRegistry;
import jp.aquafactory.gunweaversarmament.registry.SoundRegistry;
import jp.aquafactory.gunweaversarmament.spell.AbstractGunweavingSpell;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BundleItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@EventBusSubscriber(modid = GunweaversArmament.MODID)
public final class QuickReloadSpell extends AbstractSpell {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(GunweaversArmament.MODID, "quick_reload");
    private final DefaultConfig config = new DefaultConfig()
            .setSchoolResource(GunweavingSchoolRegistry.GUNWEAVING.getId())
            .setMinRarity(SpellRarity.RARE)
            .setMaxLevel(1)
            .setCooldownSeconds(30)
            .build();

    public QuickReloadSpell() {
        baseSpellPower = 0;
        spellPowerPerLevel = 0;
        baseManaCost = 100;
        manaCostPerLevel = 0;
    }

    @Override
    public ResourceLocation getSpellResource() {
        return ID;
    }

    @Override
    public DefaultConfig getDefaultConfig() {
        return config;
    }

    @Override
    public CastType getCastType() {
        return CastType.INSTANT;
    }

    @Override
    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of(SoundRegistry.WEAVING_RELOAD.get());
    }

    @Override
    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(Component.translatable("ui.gunweaversarmament.tooltip.full_reload"));
    }

    @Override
    public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity caster, MagicData magicData) {
        return caster instanceof ServerPlayer player && checkReloadTarget(player);
    }

    private static boolean checkReloadTarget(ServerPlayer player) {
        var attempt = new ReloadAttempt(false);
        if (countOrReload(player, attempt) > 0) {
            return true;
        }
        String failureKey = attempt.blockedBySpecialAmmo
                ? "ui.gunweaversarmament.no_reloadable_only_spellbullet"
                : "ui.gunweaversarmament.no_reloadable_firearm";
        AbstractGunweavingSpell.notifyFailure(player, Component.translatable(failureKey));
        return false;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void beforeCastingTick(LevelTickEvent.Pre event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        // 即時詠唱も、受付後の tick で Spellbooks がマナやスクロールの消費を確定する。
        for (ServerPlayer player : level.players()) {
            var data = MagicData.getPlayerMagicData(player);
            if (data.isCasting() && data.getCastingSpell().getSpell() instanceof QuickReloadSpell
                    && data.getCastDurationRemaining() <= 0 && !checkReloadTarget(player)) {
                Utils.serverSideCancelCast(player);
            }
        }
    }

    @Override
    public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData magicData) {
        if (!(caster instanceof ServerPlayer player)) {
            return;
        }
        int loaded = countOrReload(player, new ReloadAttempt(true));
        if (loaded == 0) {
            return;
        }
        super.onCast(level, spellLevel, caster, source, magicData);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                IronsArtificeSounds.INSTANT_RELOAD.get(), SoundSource.NEUTRAL, 1, 1);
        player.displayClientMessage(Component.translatable("item.irons_artifice.cowboy_hat.ability.gain_ammo", loaded)
                .withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }

    private static int countOrReload(ServerPlayer player, ReloadAttempt attempt) {
        var inventory = player.getInventory();
        var enderChest = player.getEnderChestInventory();
        int inventoryRounds = countOrReload(inventory.items, player, attempt)
                + countOrReload(player.getOffhandItem(), player, attempt);
        int enderRounds = 0;
        for (int slot = 0; slot < enderChest.getContainerSize(); slot++) {
            enderRounds += countOrReload(enderChest.getItem(slot), player, attempt);
        }
        if (attempt.reload && inventoryRounds > 0) {
            inventory.setChanged();
        }
        if (attempt.reload && enderRounds > 0) {
            enderChest.setChanged();
        }
        return inventoryRounds + enderRounds;
    }

    private static int countOrReload(ItemStack stack, @Nullable ServerPlayer player, ReloadAttempt attempt) {
        if (stack.isEmpty()) {
            return 0;
        }
        if (stack.getItem() instanceof GunItem gun) {
            var magazine = GunItem.getMagazine(stack);
            int missing = magazine.missing(gun.magazineCapacity());
            if (missing <= 0) {
                return 0;
            }
            if (SpellbulletChamber.hasSpecialAmmo(stack)) {
                attempt.blockedBySpecialAmmo = true;
                return 0;
            }
            if (attempt.reload) {
                GunItem.setMagazine(stack, magazine.with(gun.magazineCapacity()));
                if (GunItem.isReloading(stack)) {
                    ReloadState.remove(stack);
                    if (player != null && (stack == player.getMainHandItem() || stack == player.getOffhandItem())) {
                        GunplayManager.cancelGunAnimation(player, stack);
                    }
                }
            }
            return missing;
        }
        if (stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock) {
            var contents = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
            // 空きスロットも含めて読み取り、シュルカーボックス内の位置を維持する。
            var items = new ArrayList<ItemStack>(contents.getSlots());
            for (int slot = 0; slot < contents.getSlots(); slot++) {
                items.add(contents.getStackInSlot(slot));
            }
            int rounds = countOrReload(items, null, attempt);
            if (attempt.reload && rounds > 0) {
                stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
            }
            return rounds;
        }
        if (stack.getItem() instanceof BundleItem) {
            var contents = stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY);
            var items = contents.itemCopyStream().toList();
            int rounds = countOrReload(items, null, attempt);
            if (attempt.reload && rounds > 0) {
                stack.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(items));
            }
            return rounds;
        }
        return 0;
    }

    private static int countOrReload(List<ItemStack> items, @Nullable ServerPlayer player, ReloadAttempt attempt) {
        int rounds = 0;
        for (var item : items) {
            rounds += countOrReload(item, player, attempt);
        }
        return rounds;
    }

    private static final class ReloadAttempt {
        private final boolean reload;
        private boolean blockedBySpecialAmmo;

        private ReloadAttempt(boolean reload) {
            this.reload = reload;
        }
    }
}
