package adris.altoclef.tasks;

import adris.altoclef.AltoClef;
import adris.altoclef.tasks.movement.TimeoutWanderTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.helpers.WorldHelper;
import java.util.HashMap;
import java.util.Optional;
import net.minecraft.world.phys.Vec3;

public abstract class AbstractDoToClosestObjectTask<T> extends Task {
   private final HashMap<T, AbstractDoToClosestObjectTask.CachedHeuristic> heuristicMap = new HashMap<>();
   private T currentlyPursuing = (T)null;
   private boolean wasWandering;
   private Task goalTask = null;

   protected abstract Vec3 getPos(AltoClef var1, T var2);

   protected abstract Optional<T> getClosestTo(AltoClef var1, Vec3 var2);

   protected abstract Vec3 getOriginPos(AltoClef var1);

   protected abstract Task getGoalTask(T var1);

   protected abstract boolean isValid(AltoClef var1, T var2);

   protected Task getWanderTask(AltoClef mod) {
      return new TimeoutWanderTask(true);
   }

   public void resetSearch() {
      this.currentlyPursuing = null;
      this.heuristicMap.clear();
      this.goalTask = null;
   }

   public boolean wasWandering() {
      return this.wasWandering;
   }

   private double getCurrentCalculatedHeuristic(AltoClef mod) {
      Optional<Double> ticksRemainingOp = mod.getClientBaritone().getPathingBehavior().ticksRemainingInSegment();
      return ticksRemainingOp.orElse(Double.POSITIVE_INFINITY);
   }

   @Override
   protected Task onTick() {
      this.wasWandering = false;
      AltoClef mod = AltoClef.getInstance();
      if (this.currentlyPursuing != null && !this.isValid(mod, this.currentlyPursuing)) {
         this.heuristicMap.remove(this.currentlyPursuing);
         this.currentlyPursuing = null;
      }

      Optional<T> checkNewClosest = this.getClosestTo(mod, this.getOriginPos(mod));
      if (checkNewClosest.isPresent() && !checkNewClosest.get().equals(this.currentlyPursuing)) {
         T newClosest = checkNewClosest.get();
         if (this.currentlyPursuing == null) {
            this.currentlyPursuing = newClosest;
         } else if (this.goalTask != null) {
            this.setDebugState("Moving towards closest...");
            double currentHeuristic = this.getCurrentCalculatedHeuristic(mod);
            double closestDistanceSqr = this.getPos(mod, this.currentlyPursuing).distanceToSqr(mod.getPlayer().position());
            int lastTick = WorldHelper.getTicks();
            if (!this.heuristicMap.containsKey(this.currentlyPursuing)) {
               this.heuristicMap.put(this.currentlyPursuing, new AbstractDoToClosestObjectTask.CachedHeuristic());
            }

            AbstractDoToClosestObjectTask.CachedHeuristic h = this.heuristicMap.get(this.currentlyPursuing);
            h.updateHeuristic(currentHeuristic);
            h.updateDistance(closestDistanceSqr);
            h.setTickAttempted(lastTick);
            if (this.heuristicMap.containsKey(newClosest)) {
               AbstractDoToClosestObjectTask.CachedHeuristic maybeReAttempt = this.heuristicMap.get(newClosest);
               double maybeClosestDistance = this.getPos(mod, newClosest).distanceToSqr(mod.getPlayer().position());
               if (maybeReAttempt.getHeuristicValue() < h.getHeuristicValue() || maybeClosestDistance < maybeReAttempt.getClosestDistanceSqr() / 4.0) {
                  this.setDebugState("Retrying old heuristic!");
                  this.currentlyPursuing = newClosest;
                  maybeReAttempt.updateDistance(maybeClosestDistance);
               }
            } else {
               this.setDebugState("Trying out NEW pursuit");
               this.currentlyPursuing = newClosest;
            }
         } else {
            this.setDebugState("Waiting for move task to kick in...");
         }
      }

      if (this.currentlyPursuing != null) {
         this.goalTask = this.getGoalTask(this.currentlyPursuing);
         return this.goalTask;
      } else {
         this.goalTask = null;
         if (checkNewClosest.isEmpty()) {
            this.setDebugState("Waiting for calculations I think (wandering)");
            this.wasWandering = true;
            return this.getWanderTask(mod);
         } else {
            this.setDebugState("Waiting for calculations I think (NOT wandering)");
            return null;
         }
      }
   }

   private static class CachedHeuristic {
      private double _closestDistanceSqr;
      private int _tickAttempted;
      private double _heuristicValue;

      public CachedHeuristic() {
         this._closestDistanceSqr = Double.POSITIVE_INFINITY;
         this._heuristicValue = Double.POSITIVE_INFINITY;
      }

      public CachedHeuristic(double closestDistanceSqr, int tickAttempted, double heuristicValue) {
         this._closestDistanceSqr = closestDistanceSqr;
         this._tickAttempted = tickAttempted;
         this._heuristicValue = heuristicValue;
      }

      public double getHeuristicValue() {
         return this._heuristicValue;
      }

      public void updateHeuristic(double heuristicValue) {
         this._heuristicValue = Math.min(this._heuristicValue, heuristicValue);
      }

      public double getClosestDistanceSqr() {
         return this._closestDistanceSqr;
      }

      public void updateDistance(double closestDistanceSqr) {
         this._closestDistanceSqr = Math.min(this._closestDistanceSqr, closestDistanceSqr);
      }

      public int getTickAttempted() {
         return this._tickAttempted;
      }

      public void setTickAttempted(int tickAttempted) {
         this._tickAttempted = tickAttempted;
      }
   }
}
