package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.baritone.GoalDirectionXZ;
import baritone.api.pathing.goals.Goal;
import net.minecraft.world.phys.Vec3;

public class GoInDirectionXZTask extends CustomBaritoneGoalTask {
   private final Vec3 _origin;
   private final Vec3 _delta;
   private final double _sidePenalty;

   public GoInDirectionXZTask(Vec3 origin, Vec3 delta, double sidePenalty) {
      this._origin = origin;
      this._delta = delta;
      this._sidePenalty = sidePenalty;
   }

   private static boolean closeEnough(Vec3 a, Vec3 b) {
      return a.distanceToSqr(b) < 0.001;
   }

   @Override
   protected Goal newGoal(AltoClef mod) {
      try {
         return new GoalDirectionXZ(this._origin, this._delta, this._sidePenalty);
      } catch (Exception e) {
         Debug.logMessage("Invalid goal direction XZ (probably zero distance)");
         return null;
      }
   }

   @Override
   protected boolean isEqual(Task other) {
      return !(other instanceof GoInDirectionXZTask task) ? false : closeEnough(task._origin, this._origin) && closeEnough(task._delta, this._delta);
   }

   @Override
   protected String toDebugString() {
      return "Going in direction: <" + this._origin.x + "," + this._origin.z + "> direction: <" + this._delta.x + "," + this._delta.z + ">";
   }
}
