package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.chains.MobDefenseChain;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.baritone.GoalRunAwayFromEntities;
import baritone.api.pathing.goals.Goal;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.phys.Vec3;

public class RunAwayFromCreepersTask extends CustomBaritoneGoalTask {
   private final double _distanceToRun;

   public RunAwayFromCreepersTask(double distance) {
      this._distanceToRun = distance;
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof RunAwayFromCreepersTask task ? !(Math.abs(task._distanceToRun - this._distanceToRun) > 1.0) : false;
   }

   @Override
   protected String toDebugString() {
      return "Run " + this._distanceToRun + " blocks away from creepers";
   }

   @Override
   protected Goal newGoal(AltoClef mod) {
      mod.getClientBaritone().getPathingBehavior().forceCancel();
      return new RunAwayFromCreepersTask.GoalRunAwayFromCreepers(mod, this._distanceToRun);
   }

   private static class GoalRunAwayFromCreepers extends GoalRunAwayFromEntities {
      public GoalRunAwayFromCreepers(AltoClef mod, double distance) {
         super(mod, distance, false, 10.0);
      }

      @Override
      protected List<Entity> getEntities(AltoClef mod) {
         return new ArrayList<>(mod.getEntityTracker().getTrackedEntities(Creeper.class));
      }

      @Override
      protected double getCostOfEntity(Entity entity, int x, int y, int z) {
         return entity instanceof Creeper
            ? MobDefenseChain.getCreeperSafety(new Vec3(x + 0.5, y + 0.5, z + 0.5), (Creeper)entity)
            : super.getCostOfEntity(entity, x, y, z);
      }
   }
}
