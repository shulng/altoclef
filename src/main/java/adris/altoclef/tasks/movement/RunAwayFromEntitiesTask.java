package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.util.baritone.GoalRunAwayFromEntities;
import baritone.api.pathing.goals.Goal;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.Entity;

public abstract class RunAwayFromEntitiesTask extends CustomBaritoneGoalTask {
   private final Supplier<List<Entity>> _runAwaySupplier;
   private final double _distanceToRun;
   private final boolean _xz;
   private final double _penalty;

   public RunAwayFromEntitiesTask(Supplier<List<Entity>> toRunAwayFrom, double distanceToRun, boolean xz, double penalty) {
      this._runAwaySupplier = toRunAwayFrom;
      this._distanceToRun = distanceToRun;
      this._xz = xz;
      this._penalty = penalty;
   }

   public RunAwayFromEntitiesTask(Supplier<List<Entity>> toRunAwayFrom, double distanceToRun, double penalty) {
      this(toRunAwayFrom, distanceToRun, false, penalty);
   }

   @Override
   protected Goal newGoal(AltoClef mod) {
      return new RunAwayFromEntitiesTask.GoalRunAwayStuff(mod, this._distanceToRun, this._xz);
   }

   private class GoalRunAwayStuff extends GoalRunAwayFromEntities {
      public GoalRunAwayStuff(AltoClef mod, double distance, boolean xz) {
         super(mod, distance, xz, RunAwayFromEntitiesTask.this._penalty);
      }

      @Override
      protected List<Entity> getEntities(AltoClef mod) {
         return RunAwayFromEntitiesTask.this._runAwaySupplier.get();
      }
   }
}
