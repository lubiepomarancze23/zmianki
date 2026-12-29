package pl.zmianki;

import com.mojang.authlib.GameProfile;
import net.minecraft.block.entity.SkullBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.client.world.ClientWorld;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** FakePlayer ze skinem prawdziwego konta. */
final class FakeSkin {
    private static final String NICK = "JulciaEnjoyer";
    private static CompletableFuture<Optional<GameProfile>> profile;

    private FakeSkin() {}

    static OtherClientPlayerEntity create(ClientWorld world) {
        if (profile == null) profile = SkullBlockEntity.fetchProfileByName(NICK);
        return new OtherClientPlayerEntity(world, new GameProfile(UUID.randomUUID(), "FakePlayer")) {
            {
                // druga warstwa skina (czapka, kurtka, rękawy)
                getDataTracker().set(PLAYER_MODEL_PARTS, (byte) 127);
            }

            @Override
            public SkinTextures getSkinTextures() {
                GameProfile found = profile.isDone() && !profile.isCompletedExceptionally()
                        ? profile.join().orElse(null) : null;
                if (found == null) return super.getSkinTextures();
                return MinecraftClient.getInstance().getSkinProvider().getSkinTextures(found);
            }
        };
    }
}
