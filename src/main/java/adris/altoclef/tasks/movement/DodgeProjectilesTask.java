package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.baritone.GoalDodgeProjectiles;
import baritone.api.pathing.goals.Goal;

public class DodgeProjectilesTask extends CustomBaritoneGoalTask {
   private final double _distanceHorizontal;
   private final double _distanceVertical;

   public DodgeProjectilesTask(double distanceHorizontal, double distanceVertical) {
      this._distanceHorizontal = distanceHorizontal;
      this._distanceVertical = distanceVertical;
   }

   @Override
   protected Task onTick() {
      if (this.cachedGoal != null) {
         GoalDodgeProjectiles var1 = (GoalDodgeProjectiles)this.cachedGoal;
      }

      return super.onTick();
   }

   @Override
   protected boolean isEqual(Task other) {
      if (other instanceof DodgeProjectilesTask task) {
         return Math.abs(task._distanceHorizontal - this._distanceHorizontal) > 1.0
            ? false
            : !(Math.abs(task._distanceVertical - this._distanceVertical) > 1.0);
      } else {
         return false;
      }
   }

   @Override
   protected String toDebugString() {
      return "Dodge arrows at " + this._distanceHorizontal + " blocks away";
   }

   @Override
   protected Goal newGoal(AltoClef mod) {
      return new GoalDodgeProjectiles(mod, this._distanceHorizontal, this._distanceVertical);
   }
}
