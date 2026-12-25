package jp.aquafactory.gunweaversarmament.gametest;

import com.mojang.authlib.GameProfile;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.ironsspellbooks.api.config.SpellConfigManager;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

final class GunSpellTestHelper {
    private GunSpellTestHelper() {}

    static List<Bullet> bullets(ServerPlayer player) {
        return player.serverLevel().getEntitiesOfClass(Bullet.class, player.getBoundingBox().inflate(8),
                bullet -> bullet.getOwner() == player);
    }

    static void withPlayer(GameTestHelper helper, int mana, Consumer<ServerPlayer> verify) {
        var level = helper.getLevel();
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "gun-spell-test"));
        var position = helper.absolutePos(new BlockPos(1, 2, 1));
        player.moveTo(position.getX() + 0.5, position.getY(), position.getZ() + 0.5, 0, 0);
        level.addNewPlayer(player);
        try {
            SpellConfigManager.onDatapackSync(new OnDatapackSyncEvent(level.getServer().getPlayerList(), player));
            var data = MagicData.getPlayerMagicData(player);
            data.setServerPlayer(player);
            data.setMana(mana);
            Objects.requireNonNull(player.getAttribute(AttributeRegistry.MANA_REGEN)).setBaseValue(0);
            verify.accept(player);
        } finally {
            bullets(player).forEach(Bullet::discard);
            player.discard();
        }
    }
}
