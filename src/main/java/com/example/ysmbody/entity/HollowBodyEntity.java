package com.example.ysmbody.entity;

import com.example.ysmbody.YsmBodyMod;
import com.example.ysmbody.data.BodyContents;
import com.example.ysmbody.data.PlayerBodyAttachment;
import com.example.ysmbody.logic.YsmModelCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

public class HollowBodyEntity extends Monster {
    private static final EntityDataAccessor<ItemStack> DATA_BODY_STACK =
            SynchedEntityData.defineId(HollowBodyEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Boolean> DATA_BLACK_HOLE =
            SynchedEntityData.defineId(HollowBodyEntity.class, EntityDataSerializers.BOOLEAN);

    public HollowBodyEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.setSilent(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                // ~0.7x player walking speed
                .add(Attributes.MOVEMENT_SPEED, 0.24)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.ATTACK_DAMAGE, 0.0);
    }

    public static boolean checkHollowSpawnRules(
            EntityType<HollowBodyEntity> type,
            ServerLevelAccessor level,
            MobSpawnType spawnType,
            BlockPos pos,
            RandomSource random
    ) {
        if (level.getDifficulty() != Difficulty.HARD) {
            return false;
        }
        return Monster.checkMonsterSpawnRules(type, level, spawnType, pos, random);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_BODY_STACK, ItemStack.EMPTY);
        builder.define(DATA_BLACK_HOLE, true);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new HollowApproachAndThrowGoal(this));
        this.goalSelector.addGoal(2, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 16.0F));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    @Nullable
    public SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            MobSpawnType spawnType,
            @Nullable SpawnGroupData spawnData
    ) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, spawnType, spawnData);
        if (level instanceof ServerLevel srvLevel) {
            ensureInitializedBody(srvLevel);
        }
        return data;
    }

    public void ensureInitializedBody(ServerLevel srvLevel) {
        if (!getBodyStack().isEmpty()) return;
        String modelId = YsmModelCatalog.pickRandomModel(srvLevel);
        String displayName = formatModelDisplayName(modelId);
        BodyContents contents = BodyContents.createFresh(modelId, "-", displayName, "空体怪")
                .withBlackHoleActive(true)
                .withHollowBody(true);

        // Populate 1-2 random loot items into storedSlots (main inventory 0..26)
        List<ItemStack> slots = new ArrayList<>(contents.storedSlots());
        int lootCount = 1 + srvLevel.random.nextInt(2);
        for (int i = 0; i < lootCount; i++) {
            int slotIdx = srvLevel.random.nextInt(27);
            slots.set(slotIdx, rollRandomLoot(srvLevel.random));
        }
        contents = contents.withStoredSlots(slots);

        ItemStack bodyItem = new ItemStack(YsmBodyMod.BODY_SHELL.get());
        bodyItem.set(YsmBodyMod.BODY_CONTENTS.get(), contents);
        setBodyStack(bodyItem);
        setBlackHoleActive(true);
    }

    private static String formatModelDisplayName(String rawId) {
        if (rawId == null || rawId.isEmpty()) return "空体怪";
        int idx = rawId.lastIndexOf('/');
        if (idx < 0) idx = rawId.lastIndexOf(':');
        return idx >= 0 ? rawId.substring(idx + 1) : rawId;
    }

    private static ItemStack rollRandomLoot(RandomSource rand) {
        return switch (rand.nextInt(10)) {
            case 0 -> new ItemStack(Items.IRON_INGOT, 1 + rand.nextInt(3));
            case 1 -> new ItemStack(Items.GOLD_INGOT, 1 + rand.nextInt(2));
            case 2 -> new ItemStack(Items.EMERALD, 1 + rand.nextInt(2));
            case 3 -> new ItemStack(Items.DIAMOND, 1);
            case 4 -> new ItemStack(Items.ENDER_PEARL, 1);
            case 5 -> new ItemStack(Items.AMETHYST_SHARD, 1 + rand.nextInt(3));
            case 6 -> new ItemStack(Items.GOLDEN_APPLE, 1);
            case 7 -> new ItemStack(Items.EXPERIENCE_BOTTLE, 1 + rand.nextInt(3));
            case 8 -> new ItemStack(Items.GLOWSTONE_DUST, 2 + rand.nextInt(3));
            default -> new ItemStack(Items.SLIME_BALL, 1 + rand.nextInt(2));
        };
    }

    public ItemStack getBodyStack() {
        return this.entityData.get(DATA_BODY_STACK);
    }

    public void setBodyStack(ItemStack stack) {
        this.entityData.set(DATA_BODY_STACK, stack == null ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    public boolean isBlackHoleActive() {
        return this.entityData.get(DATA_BLACK_HOLE);
    }

    public void setBlackHoleActive(boolean active) {
        this.entityData.set(DATA_BLACK_HOLE, active);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.level() instanceof ServerLevel srvLevel && getBodyStack().isEmpty()) {
            ensureInitializedBody(srvLevel);
        }
    }

    public void throwPrankPotionAt(LivingEntity target) {
        if (this.level().isClientSide) return;
        Vec3 targetDelta = target.getDeltaMovement();
        double dx = target.getX() + targetDelta.x - this.getX();
        double dy = target.getEyeY() - 1.1 - this.getY();
        double dz = target.getZ() + targetDelta.z - this.getZ();
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        ItemStack potionStack = PotionContents.createItemStack(Items.SPLASH_POTION, YsmBodyMod.PRANK_EXCRETION_POTION);
        ThrownPotion thrown = new ThrownPotion(this.level(), this);
        thrown.setItem(potionStack);
        thrown.setXRot(thrown.getXRot() + 20.0F);
        thrown.shoot(dx, dy + horizDist * 0.2, dz, 0.75F, 4.0F);
        this.level().addFreshEntity(thrown);
    }

    // Completely silent mob
    @Override
    public boolean isSilent() {
        return true;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Nullable
    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Nullable
    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        // Silent
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        ItemStack stack = getBodyStack();
        if (!stack.isEmpty()) {
            tag.put("BodyStack", stack.save(this.registryAccess()));
        }
        tag.putBoolean("BlackHoleActive", isBlackHoleActive());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BodyStack")) {
            setBodyStack(ItemStack.parseOptional(this.registryAccess(), tag.getCompound("BodyStack")));
        }
        if (tag.contains("BlackHoleActive")) {
            setBlackHoleActive(tag.getBoolean("BlackHoleActive"));
        }
    }

    private static class HollowApproachAndThrowGoal extends Goal {
        private final HollowBodyEntity mob;
        private int throwCooldown = 20;

        public HollowApproachAndThrowGoal(HollowBodyEntity mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mob.getTarget();
            return target != null && target.isAlive() && !(target instanceof Player p && (p.isSpectator() || p.isCreative()));
        }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target == null) return;

            mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
            mob.getNavigation().moveTo(target, 1.0);

            if (throwCooldown > 0) {
                throwCooldown--;
            }

            double distSq = mob.distanceToSqr(target);
            if (throwCooldown <= 0 && distSq <= 144.0 && mob.hasLineOfSight(target)) {
                boolean shouldThrow = true;
                if (target instanceof Player p) {
                    PlayerBodyAttachment att = p.getData(YsmBodyMod.PLAYER_BODY);
                    // Only throw prank excretion potion if the target currently has a body
                    shouldThrow = att.hasBody();
                }
                if (shouldThrow) {
                    mob.throwPrankPotionAt(target);
                    throwCooldown = 70 + mob.getRandom().nextInt(30);
                } else {
                    throwCooldown = 20;
                }
            }
        }
    }
}
