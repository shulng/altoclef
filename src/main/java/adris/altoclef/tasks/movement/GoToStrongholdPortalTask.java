package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.helpers.WorldHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

public class GoToStrongholdPortalTask extends Task {
   private LocateStrongholdCoordinatesTask _locateCoordsTask;
   private final int _targetEyes;
   private final int MINIMUM_EYES = 12;
   private BlockPos _strongholdCoordinates;

   public GoToStrongholdPortalTask(int targetEyes) {
      this._targetEyes = targetEyes;
      this._strongholdCoordinates = null;
      this._locateCoordsTask = new LocateStrongholdCoordinatesTask(targetEyes);
   }

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (this._strongholdCoordinates == null) {
         StorageHelper.closeScreen();
         this._strongholdCoordinates = this._locateCoordsTask.getStrongholdCoordinates().orElse(null);
         if (this._strongholdCoordinates == null) {
            if (mod.getItemStorage().getItemCount(Items.ENDER_EYE) < 12 && mod.getEntityTracker().itemDropped(Items.ENDER_EYE)) {
               this.setDebugState("Picking up dropped eye");
               return new PickupDroppedItemTask(Items.ENDER_EYE, 12);
            }

            this.setDebugState("Triangulating stronghold...");
            return this._locateCoordsTask;
         }
      }

      if (mod.getPlayer().position().distanceTo(WorldHelper.toVec3d(this._strongholdCoordinates)) < 10.0
         && !mod.getBlockScanner().anyFound(Blocks.END_PORTAL_FRAME)) {
         mod.log("Something went wrong whilst triangulating the stronghold... either the action got disrupted or the second eye went to a different stronghold");
         mod.log("We will try to triangulate again now...");
         this._strongholdCoordinates = null;
         this._locateCoordsTask = new LocateStrongholdCoordinatesTask(this._targetEyes);
         return null;
      } else {
         this.setDebugState("Searching for Stronghold...");
         return new FastTravelTask(this._strongholdCoordinates, 300, true);
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof GoToStrongholdPortalTask;
   }

   @Override
   protected String toDebugString() {
      return "Locating Stronghold";
   }
}
