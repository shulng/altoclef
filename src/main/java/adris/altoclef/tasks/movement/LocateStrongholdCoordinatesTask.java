package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.multiversion.blockpos.BlockPosVer;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.Dimension;
import adris.altoclef.util.helpers.LookHelper;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.time.TimerGame;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.EyeOfEnder;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class LocateStrongholdCoordinatesTask extends Task {
   private static final int EYE_RETHROW_DISTANCE = 10;
   private static final int SECOND_EYE_THROW_DISTANCE = 30;
   private final int _targetEyes;
   private final int _minimumEyes;
   private final TimerGame _throwTimer = new TimerGame(5.0);
   private LocateStrongholdCoordinatesTask.EyeDirection _cachedEyeDirection = null;
   private LocateStrongholdCoordinatesTask.EyeDirection _cachedEyeDirection2 = null;
   private Entity _currentThrownEye = null;
   private Vec3i _strongholdEstimatePos = null;

   public LocateStrongholdCoordinatesTask(int targetEyes, int minimumEyes) {
      this._targetEyes = targetEyes;
      this._minimumEyes = minimumEyes;
   }

   public LocateStrongholdCoordinatesTask(int targetEyes) {
      this(targetEyes, 12);
   }

   static Vec3i calculateIntersection(Vec3 start1, Vec3 direction1, Vec3 start2, Vec3 direction2) {
      Vec3 s1 = start1;
      Vec3 s2 = start2;
      Vec3 d1 = direction1;
      Vec3 d2 = direction2;
      double t2 = (d1.z * s2.x - d1.z * s1.x - d1.x * s2.z + d1.x * s1.z) / (d1.x * d2.z - d1.z * d2.x);
      BlockPos blockPos = BlockPos.containing(start2.add(direction2.scale(t2)));
      return new Vec3i(blockPos.getX(), 0, blockPos.getZ());
   }

   @Override
   protected void onStart() {
   }

   public boolean isSearching() {
      return this._cachedEyeDirection != null;
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (WorldHelper.getCurrentDimension() != Dimension.OVERWORLD) {
         this.setDebugState("Going to overworld");
         return new DefaultGoToDimensionTask(Dimension.OVERWORLD);
      }

      if (mod.getItemStorage().getItemCount(Items.ENDER_EYE) < this._minimumEyes
         && mod.getEntityTracker().itemDropped(Items.ENDER_EYE)
         && !mod.getEntityTracker().entityFound(EyeOfEnder.class)) {
         this.setDebugState("Picking up dropped ender eye.");
         return new PickupDroppedItemTask(Items.ENDER_EYE, this._targetEyes);
      }

      if (mod.getEntityTracker().entityFound(EyeOfEnder.class)) {
         if (this._currentThrownEye == null || !this._currentThrownEye.isAlive()) {
            Debug.logMessage("New eye direction");
            Debug.logMessage(this._currentThrownEye == null ? "null" : "is not alive");
            List<EyeOfEnder> enderEyes = mod.getEntityTracker().getTrackedEntities(EyeOfEnder.class);
            if (!enderEyes.isEmpty()) {
               for (EyeOfEnder enderEye : enderEyes) {
                  this._currentThrownEye = enderEye;
               }
            }

            if (this._cachedEyeDirection2 != null) {
               this._cachedEyeDirection = null;
               this._cachedEyeDirection2 = null;
            } else if (this._cachedEyeDirection == null) {
               this._cachedEyeDirection = new LocateStrongholdCoordinatesTask.EyeDirection(this._currentThrownEye.position());
            } else {
               this._cachedEyeDirection2 = new LocateStrongholdCoordinatesTask.EyeDirection(this._currentThrownEye.position());
            }
         }

         if (this._cachedEyeDirection2 != null) {
            this._cachedEyeDirection2.updateEyePos(this._currentThrownEye.position());
         } else if (this._cachedEyeDirection != null) {
            this._cachedEyeDirection.updateEyePos(this._currentThrownEye.position());
         }

         if (mod.getEntityTracker().getClosestEntity(EyeOfEnder.class).isPresent() && !mod.getClientBaritone().getPathingBehavior().isPathing()) {
            LookHelper.lookAt(mod, mod.getEntityTracker().getClosestEntity(EyeOfEnder.class).get().getEyePosition());
         }

         this.setDebugState("Waiting for eye to travel.");
         return null;
      } else {
         if (this._cachedEyeDirection2 != null && !mod.getEntityTracker().entityFound(EyeOfEnder.class) && this._strongholdEstimatePos == null) {
            if (this._cachedEyeDirection2.getAngle() >= this._cachedEyeDirection.getAngle()) {
               Debug.logMessage("2nd eye thrown at wrong position, or points to different stronghold. Rethrowing");
               this._cachedEyeDirection = this._cachedEyeDirection2;
               this._cachedEyeDirection2 = null;
            } else {
               Vec3 throwOrigin = this._cachedEyeDirection.getOrigin();
               Vec3 throwOrigin2 = this._cachedEyeDirection2.getOrigin();
               Vec3 throwDelta = this._cachedEyeDirection.getDelta();
               Vec3 throwDelta2 = this._cachedEyeDirection2.getDelta();
               this._strongholdEstimatePos = calculateIntersection(throwOrigin, throwDelta, throwOrigin2, throwDelta2);
               Debug.logMessage(
                  "Stronghold is at "
                     + this._strongholdEstimatePos.getX()
                     + ", "
                     + this._strongholdEstimatePos.getZ()
                     + " ("
                     + (int)mod.getPlayer().position().distanceTo(Vec3.atCenterOf(this._strongholdEstimatePos))
                     + " blocks away)"
               );
            }
         }

         if (this._strongholdEstimatePos != null
            && mod.getPlayer().position().distanceTo(Vec3.atCenterOf(this._strongholdEstimatePos)) < 10.0
            && WorldHelper.getCurrentDimension() == Dimension.OVERWORLD) {
            this._strongholdEstimatePos = null;
            this._cachedEyeDirection = null;
            this._cachedEyeDirection2 = null;
         }

         if (!mod.getEntityTracker().entityFound(EyeOfEnder.class) && this._strongholdEstimatePos == null) {
            if (WorldHelper.getCurrentDimension() == Dimension.NETHER) {
               this.setDebugState("Going to overworld.");
               return new DefaultGoToDimensionTask(Dimension.OVERWORLD);
            }

            if (!mod.getItemStorage().hasItem(Items.ENDER_EYE)) {
               this.setDebugState("Collecting eye of ender.");
               return TaskCatalogue.getItemTask(Items.ENDER_EYE, 1);
            }

            if (this._cachedEyeDirection == null) {
               this.setDebugState("Throwing first eye.");
            } else {
               this.setDebugState("Throwing second eye.");
               double sqDist = mod.getPlayer().distanceToSqr(this._cachedEyeDirection.getOrigin());
               if (sqDist < 900.0 && this._cachedEyeDirection != null) {
                  return new GoInDirectionXZTask(this._cachedEyeDirection.getOrigin(), this._cachedEyeDirection.getDelta().yRot((float) (Math.PI / 2)), 1.0);
               }
            }

            if (mod.getSlotHandler().forceEquipItem(Items.ENDER_EYE)) {
               assert Minecraft.getInstance().gameMode != null;
               if (this._throwTimer.elapsed()) {
                  if (LookHelper.tryAvoidingInteractable(mod)) {
                     Minecraft.getInstance().gameMode.useItem(mod.getPlayer(), InteractionHand.MAIN_HAND);
                     this._throwTimer.reset();
                  }
               } else {
                  Minecraft.getInstance().gameMode.releaseUsingItem(mod.getPlayer());
               }
            } else {
               Debug.logWarning("Failed to equip eye of ender to throw.");
            }

            return null;
         } else {
            if ((this._cachedEyeDirection == null || this._cachedEyeDirection.hasDelta())
               && (this._cachedEyeDirection2 == null || this._cachedEyeDirection2.hasDelta())) {
               return null;
            }

            this.setDebugState("Waiting for thrown eye to appear...");
            return null;
         }
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   public Optional<BlockPos> getStrongholdCoordinates() {
      return this._strongholdEstimatePos == null
         ? Optional.empty()
         : Optional.of(new BlockPos(this._strongholdEstimatePos.getX(), 0, this._strongholdEstimatePos.getZ()));
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof LocateStrongholdCoordinatesTask;
   }

   @Override
   protected String toDebugString() {
      return "Locating stronghold coordinates";
   }

   @Override
   public boolean isFinished() {
      return this._strongholdEstimatePos != null;
   }

   private static class EyeDirection {
      private final Vec3 _start;
      private Vec3 _end;

      public EyeDirection(Vec3 startPos) {
         this._start = startPos;
      }

      public void updateEyePos(Vec3 endPos) {
         this._end = endPos;
      }

      public Vec3 getOrigin() {
         return this._start;
      }

      public Vec3 getDelta() {
         return this._end == null ? Vec3.ZERO : this._end.subtract(this._start);
      }

      public double getAngle() {
         return this._end == null ? 0.0 : Math.atan2(this.getDelta().x(), this.getDelta().z());
      }

      public boolean hasDelta() {
         return this._end != null && this.getDelta().lengthSqr() > 1.0E-5;
      }
   }
}
