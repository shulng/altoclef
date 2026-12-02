package adris.altoclef.util.progresscheck;

import adris.altoclef.AltoClef;
import adris.altoclef.util.helpers.WorldHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

public class MovementProgressChecker {
   private final IProgressChecker<Vec3> distanceChecker;
   private final IProgressChecker<Double> mineChecker;
   private BlockPos lastBreakingBlock = null;

   public MovementProgressChecker(double distanceTimeout, double minDistance, double mineTimeout, double minMineProgress, int attempts) {
      this.distanceChecker = new ProgressCheckerRetry<>(new DistanceProgressChecker(distanceTimeout, minDistance), attempts);
      this.mineChecker = new LinearProgressChecker(mineTimeout, minMineProgress);
   }

   public MovementProgressChecker(double distanceTimeout, double minDistance, double mineTimeout, double minMineProgress) {
      this(distanceTimeout, minDistance, mineTimeout, minMineProgress, 1);
   }

   public MovementProgressChecker(int attempts) {
      this(6.0, 0.1, 0.5, 0.001, attempts);
   }

   public MovementProgressChecker() {
      this(1);
   }

   public boolean check(AltoClef mod) {
      return this.check(mod, null);
   }

   public boolean check(AltoClef mod, BlockPos expectedBreakingBlock) {
      if (mod.getFoodChain().needsToEat()) {
         this.distanceChecker.reset();
         this.mineChecker.reset();
      }

      if (mod.getControllerExtras().isBreakingBlock()) {
         BlockPos breakBlock = mod.getControllerExtras().getBreakingBlockPos();
         if (expectedBreakingBlock != null && !expectedBreakingBlock.equals(breakBlock)) {
            this.mineChecker.reset();
            this.lastBreakingBlock = null;
            this.distanceChecker.setProgress(mod.getPlayer().position());
            return !this.distanceChecker.failed();
         }

         if (this.lastBreakingBlock != null && WorldHelper.isAir(this.lastBreakingBlock)) {
            this.distanceChecker.reset();
            this.mineChecker.reset();
         }

         this.lastBreakingBlock = breakBlock;
         this.mineChecker.setProgress(mod.getControllerExtras().getBreakingBlockProgress());
         return !this.mineChecker.failed();
      } else {
         this.mineChecker.reset();
         this.distanceChecker.setProgress(mod.getPlayer().position());
         return !this.distanceChecker.failed();
      }
   }

   public void reset() {
      this.distanceChecker.reset();
      this.mineChecker.reset();
   }
}
