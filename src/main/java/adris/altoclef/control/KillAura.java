package adris.altoclef.control;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.tasks.entity.AbstractKillEntityTask;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.phys.Vec3;

public class KillAura {
   private static final int FIREBALL_RETRY_TICKS = 3;
   private final List<Mob> targets = new ArrayList<>();
   private final List<LargeFireball> fireballs = new ArrayList<>();
   private double forceFieldRange = Double.POSITIVE_INFINITY;
   private int lockedTargetId = -1;
   private int lastFireballId = -1;
   private int lastFireballAttackTick;
   public boolean attackedLastTick = false;

   public void tickStart() {
      this.targets.clear();
      this.fireballs.clear();
      this.attackedLastTick = false;
   }

   public void applyAura(Entity entity) {
      if (entity instanceof LargeFireball fireball) {
         this.fireballs.add(fireball);
      } else if (entity instanceof Mob mob) {
         this.targets.add(mob);
      }
   }

   public void setRange(double range) {
      this.forceFieldRange = range;
   }

   public void tryDeflectFireball(AltoClef mod) {
      if (mod.getModSettings().getForceFieldStrategy() != Strategy.OFF && this.deflectFireball(mod, mod.getPlayer())) {
         this.attackedLastTick = true;
      }
   }

   public void tickEnd(AltoClef mod, Entity preferredTarget) {
      Strategy strategy = mod.getModSettings().getForceFieldStrategy();
      LocalPlayer player = mod.getPlayer();
      if (strategy == Strategy.OFF || player == null) {
         this.lockedTargetId = -1;
         return;
      }

      if (this.attackedLastTick || player.isUsingItem() || player.isHandsBusy() || mod.getFoodChain().needsToEat()
         || mod.getMLGBucketChain().isFalling(mod) || !mod.getMLGBucketChain().doneMLG() || mod.getMLGBucketChain().isChorusFruiting()) {
         return;
      }

      boolean requireFullStrength = strategy != Strategy.FASTEST;
      if (requireFullStrength && player.getAttackStrengthScale(0.0F) < 1.0F) {
         return;
      }

      if (!player.onGround() && player.getDeltaMovement().y() >= 0.0 && !player.isInWater()) {
         return;
      }

      AttackTarget target = this.selectMobTarget(mod, player, preferredTarget);
      this.lockedTargetId = target == null ? -1 : target.entity().getId();
      if (target == null || requireFullStrength && AbstractKillEntityTask.equipWeapon(mod)) {
         return;
      }

      this.attackedLastTick = mod.getControllerExtras().attackMelee(target.entity(), target.aim(), requireFullStrength);
   }

   private boolean deflectFireball(AltoClef mod, LocalPlayer player) {
      if (this.fireballs.isEmpty() || !mod.getControllerExtras().canMeleeAttack(false)) {
         return false;
      }

      Vec3 eyes = player.getEyePosition();
      AttackTarget closest = null;
      double closestDistance = Double.POSITIVE_INFINITY;
      int elapsedTicks = player.tickCount - this.lastFireballAttackTick;
      for (LargeFireball fireball : this.fireballs) {
         double distance = fireball.getBoundingBox().distanceToSqr(eyes);
         if (distance >= closestDistance || fireball.getOwner() == player
            || (fireball.getId() == this.lastFireballId && elapsedTicks >= 0 && elapsedTicks < FIREBALL_RETRY_TICKS)
            || fireball.getDeltaMovement().dot(eyes.subtract(fireball.position())) < 0.0) {
            continue;
         }

         AttackTarget target = getAttackTarget(mod, fireball);
         if (target != null) {
            closest = target;
            closestDistance = distance;
         }
      }

      if (closest == null || !mod.getControllerExtras().attackMelee(closest.entity(), closest.aim(), false)) {
         return false;
      }

      this.lastFireballId = closest.entity().getId();
      this.lastFireballAttackTick = player.tickCount;
      Debug.logInternal("Attempted fireball deflection at client tick %d", player.tickCount);
      return true;
   }

   private AttackTarget selectMobTarget(AltoClef mod, LocalPlayer player, Entity preferredTarget) {
      if (preferredTarget instanceof Mob && !mod.getBehaviour().shouldExcludeFromForcefield(preferredTarget)) {
         AttackTarget preferred = getAttackTarget(mod, preferredTarget);
         if (preferred != null) {
            return preferred;
         }
      }

      Vec3 eyes = player.getEyePosition();
      AttackTarget closest = null;
      double closestDistance = Double.POSITIVE_INFINITY;
      double rangeSquared = this.forceFieldRange * this.forceFieldRange;
      for (Mob mob : this.targets) {
         double distance = mob.getBoundingBox().distanceToSqr(eyes);
         boolean locked = mob.getId() == this.lockedTargetId;
         if (distance > rangeSquared || !locked && distance >= closestDistance) {
            continue;
         }

         AttackTarget target = getAttackTarget(mod, mob);
         if (target != null) {
            if (locked) {
               return target;
            }

            closest = target;
            closestDistance = distance;
         }
      }

      return closest;
   }

   private static AttackTarget getAttackTarget(AltoClef mod, Entity entity) {
      return mod.getControllerExtras().getMeleeAttackPoint(entity).map(aim -> new AttackTarget(entity, aim)).orElse(null);
   }

   private record AttackTarget(Entity entity, Vec3 aim) {
   }

   public enum Strategy {
      OFF,
      FASTEST,
      DELAY,
      SMART;
   }
}
