package adris.altoclef.tasks.speedrun.beatgame.prioritytask.prioritycalculators;

public abstract class DistancePriorityCalculator {
   public final int minCount;
   public final int maxCount;
   protected boolean minCountSatisfied = false;
   protected boolean maxCountSatisfied = false;

   public DistancePriorityCalculator(int minCount, int maxCount) {
      this.minCount = minCount;
      this.maxCount = maxCount;
   }

   public void update(int count) {
      this.minCountSatisfied = count >= this.minCount;
      this.maxCountSatisfied = count >= this.maxCount;
   }

   public double getPriority(double distance) {
      return !Double.isInfinite(distance) && distance != 2.147483647E9 && !this.maxCountSatisfied ? this.calculatePriority(distance) : Double.NEGATIVE_INFINITY;
   }

   abstract double calculatePriority(double var1);
}
