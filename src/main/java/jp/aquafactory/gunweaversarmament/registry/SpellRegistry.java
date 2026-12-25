package jp.aquafactory.gunweaversarmament.registry;

import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import jp.aquafactory.gunweaversarmament.spell.attachfragile.AttachFragileSpell;
import jp.aquafactory.gunweaversarmament.spell.condensebullet.CondenseBulletSpell;
import jp.aquafactory.gunweaversarmament.spell.jointmagazine.JointMagazineSpell;
import jp.aquafactory.gunweaversarmament.spell.liketurret.LikeTurretSpell;
import jp.aquafactory.gunweaversarmament.spell.manabullet.ManaBulletSpell;
import jp.aquafactory.gunweaversarmament.spell.precisionshot.PrecisionShotSpell;
import jp.aquafactory.gunweaversarmament.spell.quickbullet.QuickBulletSpell;
import jp.aquafactory.gunweaversarmament.spell.quickreload.QuickReloadSpell;
import jp.aquafactory.gunweaversarmament.spell.recoiljump.RecoilJumpSpell;
import jp.aquafactory.gunweaversarmament.spell.riggedsoul.RiggedSoulSpell;
import jp.aquafactory.gunweaversarmament.spell.sparkchain.SparkChainSpell;
import jp.aquafactory.gunweaversarmament.spell.tripleburst.TripleBurstSpell;
import jp.aquafactory.gunweaversarmament.GunweaversArmament;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SpellRegistry {
    public static final DeferredRegister<AbstractSpell> SPELLS = DeferredRegister.create(
            io.redspace.ironsspellbooks.api.registry.SpellRegistry.SPELL_REGISTRY_KEY, GunweaversArmament.MODID);
    public static final DeferredHolder<AbstractSpell, ManaBulletSpell> MANA_BULLET =
            SPELLS.register("mana_bullet", ManaBulletSpell::new);
    public static final DeferredHolder<AbstractSpell, RecoilJumpSpell> RECOIL_JUMP =
            SPELLS.register("recoil_jump", RecoilJumpSpell::new);
    public static final DeferredHolder<AbstractSpell, QuickReloadSpell> QUICK_RELOAD =
            SPELLS.register("quick_reload", QuickReloadSpell::new);
    public static final DeferredHolder<AbstractSpell, QuickBulletSpell> QUICK_BULLET =
            SPELLS.register("quick_bullet", QuickBulletSpell::new);
    public static final DeferredHolder<AbstractSpell, PrecisionShotSpell> PRECISION_SHOT =
            SPELLS.register("precision_shot", PrecisionShotSpell::new);
    public static final DeferredHolder<AbstractSpell, TripleBurstSpell> TRIPLE_BURST =
            SPELLS.register("triple_burst", TripleBurstSpell::new);
    public static final DeferredHolder<AbstractSpell, LikeTurretSpell> LIKE_TURRET =
            SPELLS.register("like_turret", LikeTurretSpell::new);
    public static final DeferredHolder<AbstractSpell, RiggedSoulSpell> RIGGED_SOUL =
            SPELLS.register("rigged_soul", RiggedSoulSpell::new);
    public static final DeferredHolder<AbstractSpell, CondenseBulletSpell> CONDENSE_BULLET =
            SPELLS.register("condense_bullet", CondenseBulletSpell::new);
    public static final DeferredHolder<AbstractSpell, JointMagazineSpell> JOINT_MAGAZINE =
            SPELLS.register("joint_magazine", JointMagazineSpell::new);
    public static final DeferredHolder<AbstractSpell, SparkChainSpell> SPARK_CHAIN =
            SPELLS.register("spark_chain", SparkChainSpell::new);
    public static final DeferredHolder<AbstractSpell, AttachFragileSpell> ATTACH_FRAGILE =
            SPELLS.register("attach_fragile", AttachFragileSpell::new);

    private SpellRegistry() {
    }
}
