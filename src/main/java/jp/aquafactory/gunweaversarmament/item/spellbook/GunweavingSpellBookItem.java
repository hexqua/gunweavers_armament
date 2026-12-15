package jp.aquafactory.gunweaversarmament.item.spellbook;

import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.item.SpellBook;
import io.redspace.ironsspellbooks.item.weapons.AttributeContainer;
import io.redspace.ironsspellbooks.registries.ComponentRegistry;
import io.redspace.ironsspellbooks.util.TooltipsUtils;
import jp.aquafactory.gunweaversarmament.client.spellbook.GunweavingSpellBookRenderer;
import jp.aquafactory.gunweaversarmament.config.ServerConfig;
import jp.aquafactory.gunweaversarmament.registry.AttributeRegistry;
import jp.aquafactory.gunweaversarmament.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import org.jetbrains.annotations.NotNull;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;
import top.theillusivec4.curios.api.SlotContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static io.redspace.ironsspellbooks.api.registry.AttributeRegistry.MAX_MANA;

public final class GunweavingSpellBookItem extends SpellBook implements GeoItem {
    private static final int SPELL_SLOTS = 10;
    private static final String MANUAL_TOOLTIP = "item.gunweaversarmament.marshals_spell_manual.";
    private static final int STORED_AMMO_COLOR = 0xA2E5E5;
    private static final RawAnimation EQUIP = RawAnimation.begin().thenLoop("equip");
    private static final RawAnimation OPEN = RawAnimation.begin().thenLoop("open");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    public GunweavingSpellBookItem(Properties properties) {
        super(SPELL_SLOTS, properties.stacksTo(1).rarity(Rarity.UNCOMMON)
                .component(ComponentRegistry.SPELL_CONTAINER,
                        ISpellContainer.create(SPELL_SLOTS, true, true).mutableCopy().toImmutable()));
        withSpellbookAttributes(
                new AttributeContainer(MAX_MANA, 200, AttributeModifier.Operation.ADD_VALUE),
                new AttributeContainer(AttributeRegistry.GUNWEAVING_SPELL_POWER, 0.1,
                        AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    @Override
    public List<Component> getAttributesTooltip(List<Component> tooltips, TooltipContext context, ItemStack stack) {
        if (!stack.is(ItemRegistry.GUNWEAVERS_FIELD_MANUAL)) {
            return super.getAttributesTooltip(tooltips, context, stack);
        }

        var lines = new ArrayList<>(tooltips);
        int index = TooltipsUtils.indexOfComponent(lines, "curios.modifiers.spellbook");
        if (index < 0) {
            index = lines.size();
        } else {
            do {
                index++;
            } while (index < lines.size() && !lines.get(index).equals(Component.empty()));
        }
        lines.add(index, Component.literal(" ").append(Component.translatable(stack.getDescriptionId() + ".desc",
                ServerConfig.value(ServerConfig.SPELLBOOKS.fieldManualCooldownSeconds)))
                .withStyle(ChatFormatting.GOLD));
        return lines;
    }

    @Override
    public boolean canEquipFromUse(SlotContext slotContext, ItemStack stack) {
        return (!MarshalManualAmmo.isManual(stack) || !slotContext.entity().isShiftKeyDown())
                && super.canEquipFromUse(slotContext, stack);
    }

    @Override
    public @NotNull InteractionResultHolder<ItemStack> use(@NotNull Level level, Player player, @NotNull InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (!MarshalManualAmmo.isManual(stack) || !player.isShiftKeyDown() || player.isSpectator()) {
            return super.use(level, player, hand);
        }
        if (player instanceof ServerPlayer serverPlayer) {
            boolean priority = MarshalManualAmmo.toggle(stack);
            serverPlayer.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 0.65F);
            serverPlayer.displayClientMessage(Component.translatable(
                    "ui.gunweaversarmament.marshals_spell_manual.change_mode" + (priority ? 2 : 1))
                    .withStyle(ChatFormatting.AQUA), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, TooltipContext context, @NotNull List<Component> lines, @NotNull TooltipFlag flag) {
        if (!MarshalManualAmmo.isManual(stack)) {
            super.appendHoverText(stack, context, lines, flag);
            return;
        }

        var view = FMLEnvironment.dist == Dist.CLIENT ? manualTooltipView() : ManualTooltipView.DEFAULT;
        boolean prioritizeManual = MarshalManualAmmo.stored(stack).prioritizeManual();
        int rounds = MarshalManualAmmo.available(stack);
        var numberStyle = rounds == 0
                ? Style.EMPTY.withColor(ChatFormatting.GRAY)
                : Style.EMPTY.withColor(STORED_AMMO_COLOR);
        String summaryKey = view == ManualTooltipView.DEFAULT ? "current" : "current_compact";
        var summary = Component.translatable(MANUAL_TOOLTIP + summaryKey,
                Component.literal(Integer.toString(rounds)).setStyle(numberStyle),
                Component.literal(Integer.toString(MarshalManualAmmo.capacity())).setStyle(numberStyle),
                Component.translatable(MANUAL_TOOLTIP + (prioritizeManual ? "mode_2" : "mode_1")));

        if (view == ManualTooltipView.MANUAL_DETAILS) {
            lines.add(summary);
            lines.add(Component.empty());
            lines.add(Component.translatable(MANUAL_TOOLTIP + "desc_1",
                    ServerConfig.value(ServerConfig.SPELLBOOKS.intervalSeconds),
                    ServerConfig.value(ServerConfig.SPELLBOOKS.manaCost)).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(MANUAL_TOOLTIP + (prioritizeManual ? "desc_2.mode2" : "desc_2.mode1"))
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(MANUAL_TOOLTIP + "desc_3").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable(MANUAL_TOOLTIP + "desc_4").withStyle(ChatFormatting.GRAY));
            if (ModList.get().isLoaded("irons_spell_bullet")) {
                lines.add(Component.translatable(MANUAL_TOOLTIP + "desc_5_spellbullet").withStyle(ChatFormatting.GRAY));
            }
            return;
        }

        int originalSize = lines.size();
        super.appendHoverText(stack, context, lines, flag);
        int slotCount = TooltipsUtils.indexOfComponent(lines, "tooltip.irons_spellbooks.spellbook_spell_count");
        if (slotCount >= 0) {
            lines.add(slotCount + 1, summary);
        } else {
            if (lines.size() > originalSize) {
                lines.add(Component.empty());
            }
            lines.add(summary);
        }
    }

    @OnlyIn(Dist.CLIENT)
    private static ManualTooltipView manualTooltipView() {
        if (Screen.hasShiftDown()) {
            return ManualTooltipView.SPELL_DETAILS;
        }
        return Screen.hasControlDown() ? ManualTooltipView.MANUAL_DETAILS : ManualTooltipView.DEFAULT;
    }

    private enum ManualTooltipView {
        DEFAULT, SPELL_DETAILS, MANUAL_DETAILS
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "pose", 0, state ->
                state.setAndContinue(state.getData(DataTickets.ITEM_RENDER_PERSPECTIVE) == ItemDisplayContext.HEAD
                        ? OPEN : EQUIP)));
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(GunweavingSpellBookRenderer.PROVIDER);
    }
}
