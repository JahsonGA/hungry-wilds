package io.github.hungrywilds.mixin;

import io.github.hungrywilds.world.Hoards;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/** Checks for hoards of food as time passes. A mixin, so that all three mod loaders share one way of doing it. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void hungrywilds$checkHoards(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        Hoards.tick((ServerLevel) (Object) this);
    }
}
