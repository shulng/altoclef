package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.tasksystem.ITaskRequiresGrounded;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.Dimension;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.time.TimerGame;
import baritone.api.pathing.goals.Goal;
import baritone.api.pathing.goals.GoalBlock;
import net.minecraft.core.BlockPos;

public class GetToBlockTask extends CustomBaritoneGoalTask implements ITaskRequiresGrounded {
   private final BlockPos _position;
   private final boolean _preferStairs;
   private final Dimension _dimension;
   private int finishedTicks = 0;
   private final TimerGame wanderTimer = new TimerGame(2.0);

   public GetToBlockTask(BlockPos position, boolean preferStairs) {
      this(position, preferStairs, null);
   }

   public GetToBlockTask(BlockPos position, Dimension dimension) {
      this(position, false, dimension);
   }

   public GetToBlockTask(BlockPos position, boolean preferStairs, Dimension dimension) {
      this._dimension = dimension;
      this._position = position;
      this._preferStairs = preferStairs;
   }

   public GetToBlockTask(BlockPos position) {
      this(position, false);
   }

   @Override
   protected Task onTick() {
      if (this._dimension != null && WorldHelper.getCurrentDimension() != this._dimension) {
         return new DefaultGoToDimensionTask(this._dimension);
      }

      if (this.isFinished()) {
         this.finishedTicks++;
      } else {
         this.finishedTicks = 0;
      }

      if (this.finishedTicks > 200) {
         this.wanderTimer.reset();
         Debug.logWarning("GetToBlock was finished for 10 seconds yet is still being called, wandering");
         this.finishedTicks = 0;
         return new TimeoutWanderTask();
      } else {
         return !this.wanderTimer.elapsed() ? new TimeoutWanderTask() : super.onTick();
      }
   }

   @Override
   protected void onStart() {
      super.onStart();
      if (this._preferStairs) {
         AltoClef.getInstance().getBehaviour().push();
         AltoClef.getInstance().getBehaviour().setPreferredStairs(true);
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
      super.onStop(interruptTask);
      if (this._preferStairs) {
         AltoClef.getInstance().getBehaviour().pop();
      }
   }

   @Override
   protected boolean isEqual(Task other) {
      return !(other instanceof GetToBlockTask task)
         ? false
         : task._position.equals(this._position) && task._preferStairs == this._preferStairs && task._dimension == this._dimension;
   }

   @Override
   public boolean isFinished() {
      return super.isFinished() && (this._dimension == null || this._dimension == WorldHelper.getCurrentDimension());
   }

   @Override
   protected String toDebugString() {
      return "Getting to block " + this._position + (this._dimension != null ? " in dimension " + this._dimension : "");
   }

   @Override
   protected Goal newGoal(AltoClef mod) {
      return new GoalBlock(this._position);
   }

   @Override
   protected void onWander(AltoClef mod) {
      super.onWander(mod);
      mod.getBlockScanner().requestBlockUnreachable(this._position);
   }
}
