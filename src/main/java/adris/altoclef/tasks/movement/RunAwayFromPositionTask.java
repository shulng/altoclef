package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.tasksystem.Task;
import baritone.api.pathing.goals.Goal;
import baritone.api.pathing.goals.GoalRunAway;
import java.util.Arrays;
import net.minecraft.core.BlockPos;

public class RunAwayFromPositionTask extends CustomBaritoneGoalTask {
   private final BlockPos[] _dangerBlocks;
   private final double _distance;
   private final Integer _maintainY;

   public RunAwayFromPositionTask(double distance, BlockPos... toRunAwayFrom) {
      this(distance, null, toRunAwayFrom);
   }

   public RunAwayFromPositionTask(double distance, Integer maintainY, BlockPos... toRunAwayFrom) {
      this._distance = distance;
      this._dangerBlocks = toRunAwayFrom;
      this._maintainY = maintainY;
   }

   @Override
   protected Goal newGoal(AltoClef mod) {
      return new GoalRunAway(this._distance, this._maintainY, this._dangerBlocks);
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof RunAwayFromPositionTask task ? Arrays.equals(task._dangerBlocks, this._dangerBlocks) : false;
   }

   @Override
   protected String toDebugString() {
      return "Running away from " + Arrays.toString(this._dangerBlocks);
   }
}
