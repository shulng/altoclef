package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.tasksystem.Task;
import net.minecraft.core.BlockPos;

public class GetCloseToBlockTask extends Task {
   private final BlockPos _toApproach;
   private int _currentRange;

   public GetCloseToBlockTask(BlockPos toApproach) {
      this._toApproach = toApproach;
   }

   @Override
   protected void onStart() {
      this._currentRange = Integer.MAX_VALUE;
   }

   @Override
   protected Task onTick() {
      if (this.inRange()) {
         this._currentRange = this.getCurrentDistance() - 1;
      }

      return new GetWithinRangeOfBlockTask(this._toApproach, this._currentRange);
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   private int getCurrentDistance() {
      return (int)Math.sqrt(AltoClef.getInstance().getPlayer().blockPosition().distSqr(this._toApproach));
   }

   private boolean inRange() {
      return AltoClef.getInstance().getPlayer().blockPosition().distSqr(this._toApproach) <= this._currentRange * this._currentRange;
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof GetCloseToBlockTask task ? task._toApproach.equals(this._toApproach) : false;
   }

   @Override
   protected String toDebugString() {
      return "Approaching " + this._toApproach.toShortString();
   }
}
