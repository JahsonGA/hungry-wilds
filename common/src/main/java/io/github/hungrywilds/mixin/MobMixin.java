package io.github.hungrywilds.mixin;

import io.github.hungrywilds.HungryTags;
import io.github.hungrywilds.HungryWilds;
import io.github.hungrywilds.ai.FoodRaidGoal;
import io.github.hungrywilds.ai.HerdGoal;
import io.github.hungrywilds.ai.HungryMob;
import io.github.hungrywilds.ai.HuntGoal;
import io.github.hungrywilds.ai.SimpleAttackGoal;
import io.github.hungrywilds.world.Seasons;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives animals a hunger value that is saved with them, and the goals that act on it. */
@Mixin(Mob.class)
public abstract class MobMixin implements HungryMob {

    @Unique
    private static final String HUNGRYWILDS$TAG = "HungryWildsHunger";

    @Shadow
    @Final
    protected GoalSelector goalSelector;

    @Shadow
    @Final
    protected GoalSelector targetSelector;

    @Unique
    private float hungrywilds$hunger;

    @Unique
    private boolean hungrywilds$active;

    @Unique
    private long hungrywilds$drawnUntil;

    @Override
    public float hungrywilds$getHunger() {
        return this.hungrywilds$hunger;
    }

    @Override
    public void hungrywilds$setHunger(float hunger) {
        this.hungrywilds$hunger = Math.clamp(hunger, 0.0F, 100.0F);
    }

    @Override
    public long hungrywilds$getDrawnUntil() {
        return this.hungrywilds$drawnUntil;
    }

    @Override
    public void hungrywilds$setDrawnUntil(long gameTime) {
        this.hungrywilds$drawnUntil = gameTime;
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void hungrywilds$addGoals(EntityType<? extends Mob> type, Level level, CallbackInfo ci) {
        if (level == null || level.isClientSide() || !((Object) this instanceof PathfinderMob mob)) {
            return;
        }
        if (HungryTags.is(type, HungryTags.HERDS)) {
            this.goalSelector.addGoal(4, new HerdGoal(mob)); // After food, before strolling around
        }
        if (!HungryMob.takesPart(type)) {
            return;
        }
        this.hungrywilds$active = true;
        // Start at a random point so that a whole pack doesn't get hungry at the same moment
        this.hungrywilds$hunger = mob.getRandom().nextFloat() * 50.0F;

        this.goalSelector.addGoal(3, new FoodRaidGoal(mob, HungryTags.is(type, HungryTags.BREAKERS),
                HungryTags.is(type, HungryTags.CROP_EATERS) || HungryTags.is(type, HungryTags.FARM_ANIMALS)));
        if (HungryTags.is(type, HungryTags.PREDATORS)) {
            // Priority 5 leaves the animal's own reasons to fight, such as being hit, in charge
            this.targetSelector.addGoal(5, new HuntGoal(mob));
            // Real predators have an attack already. Only animals with no attack at all need this one
            if (mob.getAttribute(Attributes.ATTACK_DAMAGE) == null) {
                this.goalSelector.addGoal(2, new SimpleAttackGoal(mob));
            }
        }
    }

    @Inject(method = "serverAiStep", at = @At("TAIL"))
    private void hungrywilds$getHungrier(CallbackInfo ci) {
        Mob self = (Mob) (Object) this;
        if (this.hungrywilds$active && self.tickCount % 20 == 0) {
            float gained = HungryWilds.config().hungerPerSecond(Seasons.isWinter(self.level()));
            hungrywilds$setHunger(this.hungrywilds$hunger + gained);
        }
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void hungrywilds$save(ValueOutput output, CallbackInfo ci) {
        if (this.hungrywilds$active) {
            output.putFloat(HUNGRYWILDS$TAG, this.hungrywilds$hunger);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void hungrywilds$load(ValueInput input, CallbackInfo ci) {
        if (this.hungrywilds$active) {
            // An animal from before the mod was added has nothing saved, and keeps the hunger it started with
            hungrywilds$setHunger(input.getFloatOr(HUNGRYWILDS$TAG, this.hungrywilds$hunger));
        }
    }
}
