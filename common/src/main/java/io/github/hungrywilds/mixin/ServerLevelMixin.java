package io.github.hungrywilds.mixin;

import io.github.hungrywilds.world.Hoards;
import io.github.hungrywilds.world.HungryLevel;
import io.github.hungrywilds.world.LevelMemory;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/** Checks for hoards of food as time passes, and gives each dimension its own memory. A mixin, so that all three mod loaders share one way of doing it. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin implements HungryLevel {

    @Unique
    private final LevelMemory hungrywilds$memory = new LevelMemory();

    @Override
    public LevelMemory hungrywilds$memory() {
        return this.hungrywilds$memory;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void hungrywilds$checkHoards(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        Hoards.tick((ServerLevel) (Object) this);
    }
}
