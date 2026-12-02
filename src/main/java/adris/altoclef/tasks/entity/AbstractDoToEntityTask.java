package adris.altoclef.tasks.entity;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.tasks.movement.GetToEntityTask;
import adris.altoclef.tasks.movement.TimeoutWanderTask;
import adris.altoclef.tasks.speedrun.beatgame.BeatMinecraftTask;
import adris.altoclef.tasksystem.ITaskRequiresGrounded;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.LookHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.progresscheck.MovementProgressChecker;
import adris.altoclef.util.slots.Slot;
import baritone.api.pathing.goals.GoalRunAway;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;

public abstract class AbstractDoToEntityTask extends Task implements ITaskRequiresGrounded {
   protected final MovementProgressChecker progress = new MovementProgressChecker();
   private final double maintainDistance;
   private final double combatGuardLowerRange;
   private final double combatGuardLowerFieldRadius;
   private TimeoutWanderTask wanderTask;

   protected AbstractDoToEntityTask(double maintainDistance, double combatGuardLowerRange, double combatGuardLowerFieldRadius) {
      this.maintainDistance = maintainDistance;
      this.combatGuardLowerRange = combatGuardLowerRange;
      this.combatGuardLowerFieldRadius = combatGuardLowerFieldRadius;
   }

   protected AbstractDoToEntityTask(double maintainDistance) {
      this(maintainDistance, 0.0, Double.POSITIVE_INFINITY);
   }

   protected AbstractDoToEntityTask(double combatGuardLowerRange, double combatGuardLowerFieldRadius) {
      this(-1.0, combatGuardLowerRange, combatGuardLowerFieldRadius);
   }

   @Override
   protected void onStart() {
      AltoClef mod = AltoClef.getInstance();
      this.progress.reset();
      ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
      if (!cursorStack.isEmpty()) {
         Optional<Slot> moveTo = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursorStack, false);
         moveTo.ifPresent(slot -> mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP));
         if (ItemHelper.canThrowAwayStack(mod, cursorStack)) {
            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
         }

         Optional<Slot> garbage = StorageHelper.getGarbageSlot(mod);
         garbage.ifPresent(slot -> mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP));
         mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
      } else {
         StorageHelper.closeScreen();
      }
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (mod.getClientBaritone().getPathingBehavior().isPathing()) {
         this.progress.reset();
      }

      Optional<Entity> checkEntity = this.getEntityTarget(mod).filter(Entity::isAlive);
      if (checkEntity.isEmpty()) {
         mod.getMobDefenseChain().resetTargetEntity();
         mod.getMobDefenseChain().resetForceField();
      } else {
         mod.getMobDefenseChain().setTargetEntity(checkEntity.get());
      }

      if (checkEntity.isPresent()) {
         Entity entity = checkEntity.get();
         double playerReach = this.getInteractionReach(mod);
         double sqDist = entity.distanceToSqr(mod.getPlayer());
         if (sqDist < this.combatGuardLowerRange * this.combatGuardLowerRange) {
            mod.getMobDefenseChain().setForceFieldRange(this.combatGuardLowerFieldRadius);
         } else {
            mod.getMobDefenseChain().resetForceField();
         }

         double maintainDistance = this.maintainDistance >= 0.0 ? this.maintainDistance : Math.max(0.0, playerReach - 1.0);
         boolean tooClose = sqDist < maintainDistance * maintainDistance;
         boolean canReposition = this.maintainDistance < 0.0 && this.shouldRepositionAtCloseRange();
         if (tooClose && !canReposition && !mod.getClientBaritone().getCustomGoalProcess().isActive()) {
            mod.getClientBaritone().getCustomGoalProcess().setGoalAndPath(new GoalRunAway(maintainDistance, new BlockPos[]{entity.blockPosition()}));
         }

         if (!mod.getFoodChain().needsToEat()
            && !mod.getMLGBucketChain().isFalling(mod)
            && mod.getMLGBucketChain().doneMLG()
            && !mod.getMLGBucketChain().isChorusFruiting()
            && mod.getClientBaritone().getPathingBehavior().isSafeToCancel()
            && this.canInteractWithEntity(mod, entity, playerReach)) {
            this.progress.reset();
            return this.onEntityInteract(mod, entity);
         }

         if (!tooClose || canReposition) {
            this.setDebugState("Approaching target");
            if (!this.progress.check(mod)) {
               this.progress.reset();
               Debug.logMessage("Failed to get to target, blacklisting.");
               mod.getEntityTracker().requestEntityUnreachable(entity);
            }

            return new GetToEntityTask(entity, tooClose ? Math.min(1.0, maintainDistance) : maintainDistance);
         }
      }

      if (BeatMinecraftTask.isTaskRunning(mod, this.wanderTask)) {
         return this.wanderTask;
      }

      if (!mod.getClientBaritone().getPathingBehavior().isSafeToCancel()) {
         return null;
      }

      this.wanderTask = new TimeoutWanderTask();
      return this.wanderTask;
   }

   protected double getInteractionReach(AltoClef mod) {
      return mod.getModSettings().getEntityReachRange();
   }

   protected boolean shouldRepositionAtCloseRange() {
      return false;
   }

   protected boolean canInteractWithEntity(AltoClef mod, Entity entity, double reach) {
      if (!mod.getPlayer().onGround() || !mod.getControllerExtras().inRange(entity)) {
         return false;
      }

      EntityHitResult hit = LookHelper.raycast(mod.getPlayer(), entity, reach);
      return hit != null && hit.getType() == Type.ENTITY;
   }

   @Override
   protected boolean isEqual(Task other) {
      if (other instanceof AbstractDoToEntityTask task) {
         if (!this.doubleCheck(task.maintainDistance, this.maintainDistance)) {
            return false;
         } else if (!this.doubleCheck(task.combatGuardLowerFieldRadius, this.combatGuardLowerFieldRadius)) {
            return false;
         } else {
            return !this.doubleCheck(task.combatGuardLowerRange, this.combatGuardLowerRange) ? false : this.isSubEqual(task);
         }
      } else {
         return false;
      }
   }

   private boolean doubleCheck(double a, double b) {
      return Double.isInfinite(a) == Double.isInfinite(b) ? true : Math.abs(a - b) < 0.1;
   }

   protected abstract boolean isSubEqual(AbstractDoToEntityTask var1);

   protected abstract Task onEntityInteract(AltoClef var1, Entity var2);

   @Override
   protected void onStop(Task interruptTask) {
      AltoClef mod = AltoClef.getInstance();
      mod.getMobDefenseChain().setTargetEntity(null);
      mod.getMobDefenseChain().resetForceField();
   }

   protected abstract Optional<Entity> getEntityTarget(AltoClef var1);
}
