package adris.altoclef.tasks.resources;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.tasks.ResourceTask;
import adris.altoclef.tasks.construction.PlaceObsidianBucketTask;
import adris.altoclef.tasks.movement.TimeoutWanderTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.Dimension;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.MiningRequirement;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.progresscheck.MovementProgressChecker;
import adris.altoclef.util.time.TimerGame;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class CollectObsidianTask extends ResourceTask {
   private final TimerGame _placeWaterTimeout = new TimerGame(6.0);
   private final MovementProgressChecker _lavaTimeout = new MovementProgressChecker();
   private final Set<BlockPos> _lavaBlacklist = new HashSet<>();
   private final int _count;
   private Task _forceCompleteTask = null;
   private BlockPos _lavaWaitCurrentPos;
   private PlaceObsidianBucketTask _placeObsidianTask;

   public CollectObsidianTask(int count) {
      super(Items.OBSIDIAN, count);
      this._count = count;
   }

   private static BlockPos getLavaStructurePos(BlockPos lavaPos) {
      return lavaPos.offset(1, 1, 0);
   }

   private static BlockPos getLavaWaterPos(BlockPos lavaPos) {
      return lavaPos.above();
   }

   private static BlockPos getGoodObsidianPosition(AltoClef mod) {
      BlockPos start = mod.getPlayer().blockPosition().offset(-3, -3, -3);
      BlockPos end = mod.getPlayer().blockPosition().offset(3, 3, 3);

      for (BlockPos pos : WorldHelper.scanRegion(start, end)) {
         if (!WorldHelper.canBreak(pos) || !WorldHelper.canPlace(pos)) {
            return null;
         }
      }

      return mod.getPlayer().blockPosition();
   }

   @Override
   protected boolean shouldAvoidPickingUp(AltoClef mod) {
      return false;
   }

   @Override
   protected void onResourceStart(AltoClef mod) {
      mod.getBehaviour().push();
      mod.getBehaviour().setRayTracingFluidHandling(Fluid.SOURCE_ONLY);
      mod.getBehaviour()
         .avoidBlockPlacing(
            pos -> this._lavaWaitCurrentPos == null ? false : pos.equals(this._lavaWaitCurrentPos) || pos.equals(getLavaWaterPos(this._lavaWaitCurrentPos))
         );
      mod.getBehaviour().avoidBlockBreaking(pos -> this._lavaWaitCurrentPos != null ? pos.equals(getLavaStructurePos(this._lavaWaitCurrentPos)) : false);
   }

   @Override
   protected Task onResourceTick(AltoClef mod) {
      if (this._lavaWaitCurrentPos != null
         && mod.getChunkTracker().isChunkLoaded(this._lavaWaitCurrentPos)
         && mod.getWorld().getBlockState(this._lavaWaitCurrentPos).getBlock() != Blocks.LAVA) {
         this._lavaWaitCurrentPos = null;
      }

      if (!StorageHelper.miningRequirementMet(MiningRequirement.DIAMOND)) {
         this.setDebugState("Getting diamond pickaxe first");
         return new SatisfyMiningRequirementTask(MiningRequirement.DIAMOND);
      }

      if (this._forceCompleteTask != null && this._forceCompleteTask.isActive() && !this._forceCompleteTask.isFinished()) {
         return this._forceCompleteTask;
      }

      Predicate<BlockPos> goodObsidian = blockPos -> blockPos.closerToCenterThan(mod.getPlayer().position(), 800.0) && WorldHelper.canBreak(blockPos);
      if (mod.getBlockScanner().anyFound(goodObsidian, Blocks.OBSIDIAN) || mod.getEntityTracker().itemDropped(Items.OBSIDIAN)) {
         this.setDebugState("Mining/Collecting obsidian");
         this._placeObsidianTask = null;
         return new MineAndCollectTask(new ItemTarget(Items.OBSIDIAN, this._count), new Block[]{Blocks.OBSIDIAN}, MiningRequirement.DIAMOND);
      }

      if (WorldHelper.getCurrentDimension() == Dimension.NETHER) {
         double AVERAGE_GOLD_PER_OBSIDIAN = 11.475;
         int gold_buffer = (int)(11.475 * this._count);
         this.setDebugState("We can't place water, so we're trading for obsidian");
         return new TradeWithPiglinsTask(gold_buffer, Items.OBSIDIAN, this._count);
      }

      if (this._placeObsidianTask == null) {
         BlockPos goodPos = getGoodObsidianPosition(mod);
         if (goodPos == null) {
            this.setDebugState("Walking until we find a spot to place obsidian");
            return new TimeoutWanderTask();
         }

         this._placeObsidianTask = new PlaceObsidianBucketTask(goodPos);
      }

      if (this._placeObsidianTask != null
         && !mod.getItemStorage().hasItem(Items.LAVA_BUCKET)
         && !this._placeObsidianTask.getPos().closerToCenterThan(mod.getPlayer().position(), 4.0)) {
         BlockPos goodPos = getGoodObsidianPosition(mod);
         if (goodPos != null) {
            Debug.logMessage("(nudged obsidian target closer)");
            this._placeObsidianTask = new PlaceObsidianBucketTask(goodPos);
         }
      }

      this.setDebugState("Placing Obsidian");
      return this._placeObsidianTask;
   }

   @Override
   protected void onResourceStop(AltoClef mod, Task interruptTask) {
      mod.getBehaviour().pop();
   }

   @Override
   protected boolean isEqualResource(ResourceTask other) {
      return other instanceof CollectObsidianTask task ? task._count == this._count : false;
   }

   @Override
   protected String toDebugStringName() {
      return "Collect " + this._count + " blocks of obsidian";
   }
}
