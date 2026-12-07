package jp.aquafactory.gunweaversarmament.item.spellbook;

import io.redspace.ironsspellbooks.item.SpellBook;
import io.redspace.ironsspellbooks.item.weapons.AttributeContainer;
import jp.aquafactory.gunweaversarmament.client.spellbook.GunweavingSpellBookRenderer;
import jp.aquafactory.gunweaversarmament.registry.AttributeRegistry;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.Rarity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.constant.DataTickets;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

import static io.redspace.ironsspellbooks.api.registry.AttributeRegistry.MAX_MANA;

public final class GunweavingSpellBookItem extends SpellBook implements GeoItem {
    private static final RawAnimation EQUIP = RawAnimation.begin().thenLoop("equip");
    private static final RawAnimation OPEN = RawAnimation.begin().thenLoop("open");

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    public GunweavingSpellBookItem(Properties properties) {
        super(10, properties.stacksTo(1).rarity(Rarity.UNCOMMON));
        withSpellbookAttributes(
                new AttributeContainer(MAX_MANA, 200, AttributeModifier.Operation.ADD_VALUE),
                new AttributeContainer(AttributeRegistry.GUNWEAVING_SPELL_POWER, 0.1,
                        AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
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
