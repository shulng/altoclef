package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.Dimension;
import adris.altoclef.util.helpers.WorldHelper;
import baritone.api.pathing.goals.Goal;
import baritone.api.pathing.goals.GoalYLevel;

public class GetToYTask extends CustomBaritoneGoalTask {
   private final int _yLevel;
   private final Dimension _dimension;

   public GetToYTask(int ylevel, Dimension dimension) {
      this._yLevel = ylevel;
      this._dimension = dimension;
   }

   public GetToYTask(int ylevel) {
      this(ylevel, null);
   }

   @Override
   protected Task onTick() {
      return this._dimension != null && WorldHelper.getCurrentDimension() != this._dimension ? new DefaultGoToDimensionTask(this._dimension) : super.onTick();
   }

   @Override
   protected Goal newGoal(AltoClef mod) {
      return new GoalYLevel(this._yLevel);
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof GetToYTask task ? task._yLevel == this._yLevel : false;
   }

   @Override
   protected String toDebugString() {
      return "Going to y=" + this._yLevel + (this._dimension != null ? "in dimension" + this._dimension : "");
   }
}
