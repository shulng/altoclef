package adris.altoclef.chains;

import adris.altoclef.AltoClef;
import adris.altoclef.control.KillAura;
import adris.altoclef.multiversion.item.ItemHelper;
import adris.altoclef.multiversion.versionedfields.Entities;
import adris.altoclef.tasks.entity.AbstractKillEntityTask;
import adris.altoclef.tasks.entity.KillEntityTask;
import adris.altoclef.tasks.movement.EvadeAttackTask;
import adris.altoclef.tasks.movement.RunAwayFromCreepersTask;
import adris.altoclef.tasks.movement.RunAwayFromHostilesTask;
import adris.altoclef.tasks.speedrun.DragonBreathTracker;
import adris.altoclef.tasksystem.TaskChain;
import adris.altoclef.tasksystem.TaskRunner;
import adris.altoclef.util.helpers.BaritoneHelper;
import adris.altoclef.util.helpers.CombatPrediction;
import adris.altoclef.util.helpers.EntityHelper;
import adris.altoclef.util.helpers.LookHelper;
import adris.altoclef.util.helpers.WorldHelper;
import baritone.Baritone;
import baritone.api.utils.Rotation;
import baritone.api.utils.input.Input;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.spider.CaveSpider;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.zombie.Drowned;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.monster.cubemob.MagmaCube;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.monster.skeleton.Stray;
import net.minecraft.world.entity.monster.illager.Vindicator;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.skeleton.WitherSkeleton;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinBrute;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

public class MobDefenseChain extends SingleTaskChain {
   private static final double DANGER_KEEP_DISTANCE = 30.0;
   private static final double CREEPER_KEEP_DISTANCE = 10.0;
   private static final double SAFE_KEEP_DISTANCE = 8.0;
   private static final int SHIELD_RELEASE_DELAY = 2;
   private static final List<Class<? extends Entity>> ignoredMobs = List.of(
      Entities.WARDEN,
      WitherBoss.class,
      Enderman.class,
      Blaze.class,
      WitherSkeleton.class,
      Hoglin.class,
      Zoglin.class,
      PiglinBrute.class,
      Vindicator.class,
      MagmaCube.class
   );
   private final DragonBreathTracker dragonBreathTracker = new DragonBreathTracker();
   private final KillAura killAura = new KillAura();
   private final EvadeAttackTask evadeTask = new EvadeAttackTask();
   private Entity targetEntity;
   private LivingEntity lockedOnEntity;
   private CombatPrediction.Action previousDefense;
   private int shieldReleaseDelay;
   private boolean doingFunkyStuff = false;
   private boolean wasPuttingOutFire = false;

   public MobDefenseChain(TaskRunner runner) {
      super(runner);
   }

   public static double getCreeperSafety(Vec3 pos, Creeper creeper) {
      double distance = creeper.distanceToSqr(pos);
      float fuse = creeper.getSwelling(1.0F);
      return fuse <= 0.001F ? distance : distance * 0.2;
   }

   private static int getDangerousnessScore(List<LivingEntity> toDealWithList) {
      int numberOfProblematicEntities = toDealWithList.size();

      for (LivingEntity toDealWith : toDealWithList) {
         if (toDealWith instanceof Enderman || toDealWith instanceof Slime || toDealWith instanceof Blaze) {
            numberOfProblematicEntities++;
         } else if (toDealWith instanceof Drowned && toDealWith.getMainHandItem().is(Items.TRIDENT)) {
            numberOfProblematicEntities += 5;
         }
      }

      return numberOfProblematicEntities;
   }

   public boolean isShielding() {
      return this.evadeTask.isShielding();
   }

   private boolean escapeDragonBreath(AltoClef mod) {
      this.dragonBreathTracker.updateBreath(mod);

      for (BlockPos playerIn : WorldHelper.getBlocksTouchingPlayer()) {
         if (this.dragonBreathTracker.isTouchingDragonBreath(playerIn)) {
            return true;
         }
      }

      return false;
   }

   @Override
   public float getPriority() {
      AltoClef mod = AltoClef.getInstance();
      this.doingFunkyStuff = false;
      if (!AltoClef.inGame() || !mod.getModSettings().isMobDefense() || mod.getWorld().getDifficulty() == Difficulty.PEACEFUL
         || mod.getPlayer().isSpectator() || !mod.getPlayer().isAlive() || mod.getPlayer().isInLava()
         || mod.getMLGBucketChain().isFalling(mod) || !mod.getMLGBucketChain().doneMLG() || mod.getMLGBucketChain().isChorusFruiting()) {
         this.clearDefense(mod);
         this.setTask(null);
         return Float.NEGATIVE_INFINITY;
      }

      BlockPos fireBlock = this.isInsideFireAndOnFire(mod);
      if (fireBlock != null) {
         this.setTask(null);
         this.putOutFire(mod, fireBlock);
         this.wasPuttingOutFire = true;
         return 0.0F;
      }

      this.releaseFireAttack(mod);
      boolean eating = mod.getFoodChain().needsToEat() || mod.getFoodChain().isTryingToEat();
      boolean screenOpen = Minecraft.getInstance().gui.screen() != null;
      if (!eating && !screenOpen) {
         this.collectForceFieldTargets(mod);
         this.killAura.tryDeflectFireball(mod);
      }

      LocalPlayer player = mod.getPlayer();
      List<LivingEntity> hostiles = this.getHostiles(mod);
      Creeper creeper = this.getClosestFusingCreeper(mod);
      Mob melee = eating || player.hurtTime > 0 ? null : getApproachingMelee(player, hostiles);
      CombatPrediction.Decision defense = screenOpen ? null : CombatPrediction.choose(mod, creeper, melee, this.previousDefense);
      if (defense != null) {
         this.previousDefense = defense.action();
         this.shieldReleaseDelay = defense.action() == CombatPrediction.Action.SHIELD ? SHIELD_RELEASE_DELAY : 0;
         this.evadeTask.setDecision(defense);
         this.setTask(this.evadeTask);
         this.doingFunkyStuff = true;
         return 85.0F;
      }

      if (this.mainTask == this.evadeTask && this.shieldReleaseDelay > 0 && this.evadeTask.isShielding()
         && !screenOpen && mod.getClientBaritone().getPathingBehavior().isSafeToCancel()) {
         this.shieldReleaseDelay--;
         this.doingFunkyStuff = true;
         return 85.0F;
      }

      this.previousDefense = null;
      this.shieldReleaseDelay = 0;
      if (this.mainTask == this.evadeTask) {
         this.setTask(null);
      }

      if (creeper != null) {
         this.doingFunkyStuff = true;
         this.setTask(new RunAwayFromCreepersTask(CREEPER_KEEP_DISTANCE));
         return 70.0F + creeper.getSwelling(1.0F) * 15.0F;
      }

      if (player.getHealth() <= 10.0F && this.getUniversallyDangerousMob(mod).isPresent()) {
         this.setTask(new RunAwayFromHostilesTask(DANGER_KEEP_DISTANCE, true));
         return 80.0F;
      }

      if (eating || screenOpen) {
         this.setTask(null);
         return Float.NEGATIVE_INFINITY;
      }

      Entity preferredTarget = this.getAttackTarget(mod);
      this.killAura.tickEnd(mod, preferredTarget);
      boolean surrounded = WorldHelper.isSurrounded(hostiles);
      if (this.isInDanger(mod, hostiles) && !this.escapeDragonBreath(mod) && !mod.getFoodChain().isShouldStop()
         && (this.targetEntity == null || surrounded)) {
         this.setTask(new RunAwayFromHostilesTask(DANGER_KEEP_DISTANCE, true));
         return 70.0F;
      }

      if (mod.getModSettings().shouldDealWithAnnoyingHostiles()) {
         TaskChain running = mod.getTaskRunner().getCurrentTaskChain();
         if (preferredTarget != null && running != this && !surrounded) {
            this.setTask(null);
            return 0.0F;
         }

         List<LivingEntity> targets = this.getCombatTargets(mod, hostiles);
         if (!targets.isEmpty()) {
            Item weapon = AbstractKillEntityTask.bestWeapon(mod);
            float damage = ItemHelper.isWeapon(weapon) ? ItemHelper.weaponDamage(weapon) : 1.0F;
            int shield = hasShield(mod) && ItemHelper.isWeapon(weapon) ? 3 : 0;
            int canFight = (int)Math.ceil(player.getArmorValue() * 3.6 / 20.0 + damage * 0.8 + shield);
            if (canFight < getDangerousnessScore(targets)) {
               this.setTask(new RunAwayFromHostilesTask(DANGER_KEEP_DISTANCE, true));
               return 80.0F;
            }

            if (!targets.contains(this.lockedOnEntity)) {
               this.lockedOnEntity = targets.getFirst();
            }

            this.setTask(new KillEntityTask(this.lockedOnEntity));
            return 65.0F;
         }
      }

      this.lockedOnEntity = null;
      this.setTask(null);
      return 0.0F;
   }

   private static boolean hasShield(AltoClef mod) {
      return mod.getItemStorage().hasItem(Items.SHIELD) || mod.getItemStorage().hasItemInOffhand(Items.SHIELD);
   }

   private List<LivingEntity> getHostiles(AltoClef mod) {
      List<LivingEntity> hostiles = mod.getEntityTracker().getHostiles();
      synchronized (BaritoneHelper.MINECRAFT_LOCK) {
         return hostiles.stream().filter(entity -> entity.isAlive() && !mod.getBehaviour().shouldExcludeFromForcefield(entity)).toList();
      }
   }

   private static Mob getApproachingMelee(LocalPlayer player, List<LivingEntity> hostiles) {
      Mob closest = null;
      double distance = 4.0 * 4.0;
      for (LivingEntity hostile : hostiles) {
         double candidate = hostile.distanceToSqr(player);
         if (candidate < distance && hostile instanceof Mob mob && mob.isAggressive() && !(mob instanceof RangedAttackMob) && !(mob instanceof Creeper)) {
            closest = mob;
            distance = candidate;
         }
      }

      return closest;
   }

   private List<LivingEntity> getCombatTargets(AltoClef mod, List<LivingEntity> hostiles) {
      List<LivingEntity> targets = new ArrayList<>();
      LocalPlayer player = mod.getPlayer();
      int rangedRange = hasShield(mod) ? 20 : 35;
      for (LivingEntity hostile : hostiles) {
         boolean rangedOrPoisonous = hostile instanceof Skeleton || hostile instanceof Witch || hostile instanceof Pillager
            || hostile instanceof Piglin || hostile instanceof Stray || hostile instanceof CaveSpider;
         if (hostile.closerThan(player, rangedOrPoisonous ? rangedRange : CREEPER_KEEP_DISTANCE)
            && mod.getEntityTracker().isEntityReachable(hostile)
            && (player.getHealth() <= 10.0F || ignoredMobs.stream().noneMatch(type -> type.isInstance(hostile)))) {
            targets.add(hostile);
         }
      }

      targets.sort(Comparator.comparingDouble(player::distanceToSqr));
      return targets;
   }

   private Entity getAttackTarget(AltoClef mod) {
      TaskChain running = mod.getTaskRunner().getCurrentTaskChain();
      if (this.targetEntity != null && this.targetEntity.isAlive() && running != null
         && running.getTasks().stream().anyMatch(task -> task instanceof AbstractKillEntityTask)) {
         return this.targetEntity;
      }

      return null;
   }

   private BlockPos isInsideFireAndOnFire(AltoClef mod) {
      boolean onFire = mod.getPlayer().isOnFire();
      if (!onFire) {
         return null;
      }

      BlockPos p = mod.getPlayer().blockPosition();
      BlockPos[] toCheck = new BlockPos[]{
         p, p.offset(1, 0, 0), p.offset(1, 0, -1), p.offset(0, 0, -1), p.offset(-1, 0, -1), p.offset(-1, 0, 0), p.offset(-1, 0, 1), p.offset(0, 0, 1), p.offset(1, 0, 1)
      };

      for (BlockPos check : toCheck) {
         Block b = mod.getWorld().getBlockState(check).getBlock();
         if (b instanceof BaseFireBlock) {
            return check;
         }
      }

      return null;
   }

   private void putOutFire(AltoClef mod, BlockPos pos) {
      Optional<Rotation> reach = LookHelper.getReach(pos);
      if (reach.isPresent()) {
         Baritone b = mod.getClientBaritone();
         if (LookHelper.isLookingAt(mod, pos)) {
            b.getPathingBehavior().requestPause();
            b.getInputOverrideHandler().setInputForceState(Input.CLICK_LEFT, true);
            return;
         }

         LookHelper.lookAt(reach.get());
      }
   }

   private void collectForceFieldTargets(AltoClef mod) {
      this.killAura.tickStart();
      List<Entity> entities = mod.getEntityTracker().getCloseEntities();

      synchronized (BaritoneHelper.MINECRAFT_LOCK) {
         for (Entity entity : entities) {
            if (!mod.getBehaviour().shouldExcludeFromForcefield(entity)
               && (entity instanceof LargeFireball || EntityHelper.isProbablyHostileToPlayer(mod, entity))) {
               this.killAura.applyAura(entity);
            }
         }
      }

   }

   private Creeper getClosestFusingCreeper(AltoClef mod) {
      double worstSafety = Double.POSITIVE_INFINITY;
      Creeper target = null;

      List<Creeper> creepers = mod.getEntityTracker().getTrackedEntities(Creeper.class);
      synchronized (BaritoneHelper.MINECRAFT_LOCK) {
         for (Creeper creeper : creepers) {
            double range = creeper.isPowered() ? 14.0 : CREEPER_KEEP_DISTANCE;
            if (!creeper.isAlive() || !creeper.closerThan(mod.getPlayer(), range) || creeper.getSwellDir() <= 0 && !creeper.isIgnited()) {
               continue;
            }

            double safety = getCreeperSafety(mod.getPlayer().position(), creeper);
            if (safety < worstSafety) {
               target = creeper;
               worstSafety = safety;
            }
         }
      }

      return target;
   }

   private Optional<Entity> getUniversallyDangerousMob(AltoClef mod) {
      Class<?>[] dangerousMobs = new Class[]{
         Entities.WARDEN, WitherBoss.class, WitherSkeleton.class, Hoglin.class, Zoglin.class, PiglinBrute.class, Vindicator.class
      };
      double range = 6.0;

      for (Class<?> dangerous : dangerousMobs) {
         Optional<Entity> entity = mod.getEntityTracker().getClosestEntity(dangerous);
         if (entity.isPresent() && entity.get().distanceToSqr(mod.getPlayer()) < range * range && EntityHelper.isAngryAtPlayer(mod, entity.get())) {
            return entity;
         }
      }

      return Optional.empty();
   }

   private boolean isInDanger(AltoClef mod, List<LivingEntity> hostiles) {
      if (hostiles.stream().noneMatch(entity -> entity.closerThan(mod.getPlayer(), SAFE_KEEP_DISTANCE))) {
         return false;
      }

      boolean witchNearby = mod.getEntityTracker().entityFound(Witch.class);
      return WorldHelper.isVulnerable() || mod.getPlayer().getHealth() <= 10.0F && !witchNearby
         || mod.getPlayer().hasEffect(MobEffects.WITHER) || mod.getPlayer().hasEffect(MobEffects.POISON) && !witchNearby;
   }

   private void releaseFireAttack(AltoClef mod) {
      if (this.wasPuttingOutFire) {
         mod.getClientBaritone().getInputOverrideHandler().setInputForceState(Input.CLICK_LEFT, false);
         this.wasPuttingOutFire = false;
      }
   }

   private void clearDefense(AltoClef mod) {
      this.releaseFireAttack(mod);
      this.previousDefense = null;
      this.shieldReleaseDelay = 0;
      this.lockedOnEntity = null;
   }

   public void setTargetEntity(Entity entity) {
      this.targetEntity = entity;
   }

   public void resetTargetEntity() {
      this.targetEntity = null;
   }

   public void setForceFieldRange(double range) {
      this.killAura.setRange(range);
   }

   public void resetForceField() {
      this.killAura.setRange(Double.POSITIVE_INFINITY);
   }

   public boolean isDoingAcrobatics() {
      return this.doingFunkyStuff;
   }

   public boolean isPuttingOutFire() {
      return this.wasPuttingOutFire;
   }

   @Override
   public boolean isActive() {
      return true;
   }

   @Override
   protected void onTaskFinish(AltoClef mod) {
      this.setTask(null);
   }

   @Override
   protected void onStop() {
      super.onStop();
      this.clearDefense(AltoClef.getInstance());
   }

   @Override
   public String getName() {
      return "Mob Defense";
   }
}
