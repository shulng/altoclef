package adris.altoclef.tasks.resources;

import adris.altoclef.AltoClef;
import adris.altoclef.multiversion.blockpos.BlockPosVer;
import adris.altoclef.tasks.DoToClosestBlockTask;
import adris.altoclef.tasks.InteractWithBlockTask;
import adris.altoclef.tasks.ResourceTask;
import adris.altoclef.tasks.construction.DestroyBlockTask;
import adris.altoclef.tasks.movement.PickupDroppedItemTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.StlHelper;
import adris.altoclef.util.helpers.WorldHelper;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;

public class CollectCropTask extends ResourceTask {
   private final ItemTarget _cropToCollect;
   private final Item[] _cropSeed;
   private final Predicate<BlockPos> _canBreak;
   private final Block[] _cropBlock;
   private final Set<BlockPos> _emptyCropland = new HashSet<>();
   private final Task _collectSeedTask;
   private final HashSet<BlockPos> _wasFullyGrown = new HashSet<>();

   public CollectCropTask(ItemTarget cropToCollect, Block[] cropBlock, Item[] cropSeed, Predicate<BlockPos> canBreak) {
      super(cropToCollect);
      this._cropToCollect = cropToCollect;
      this._cropSeed = cropSeed;
      this._canBreak = canBreak;
      this._cropBlock = cropBlock;
      this._collectSeedTask = new PickupDroppedItemTask(new ItemTarget(cropSeed, 1), true);
   }

   public CollectCropTask(ItemTarget cropToCollect, Block[] cropBlock, Item... cropSeed) {
      this(cropToCollect, cropBlock, cropSeed, canBreak -> true);
   }

   public CollectCropTask(ItemTarget cropToCollect, Block cropBlock, Item... cropSeed) {
      this(cropToCollect, new Block[]{cropBlock}, cropSeed);
   }

   public CollectCropTask(Item cropItem, int count, Block cropBlock, Item... cropSeed) {
      this(new ItemTarget(cropItem, count), cropBlock, cropSeed);
   }

   @Override
   protected boolean shouldAvoidPickingUp(AltoClef mod) {
      return false;
   }

   @Override
   protected void onResourceStart(AltoClef mod) {
   }

   @Override
   protected Task onResourceTick(AltoClef mod) {
      if (this.hasEmptyCrops(mod) && mod.getModSettings().shouldReplantCrops() && !mod.getItemStorage().hasItem(this._cropSeed)) {
         if (this._collectSeedTask.isActive() && !this._collectSeedTask.isFinished()) {
            this.setDebugState("Picking up dropped seeds");
            return this._collectSeedTask;
         }

         if (mod.getEntityTracker().itemDropped(this._cropSeed)) {
            Optional<ItemEntity> closest = mod.getEntityTracker().getClosestItemDrop(mod.getPlayer().position(), this._cropSeed);
            if (closest.isPresent() && closest.get().closerThan(mod.getPlayer(), 7.0)) {
               return this._collectSeedTask;
            }
         }
      }

      if (this.shouldReplantNow(mod)) {
         this.setDebugState("Replanting...");
         this._emptyCropland.removeIf(blockPos -> !this.isEmptyCrop(mod, blockPos));
         assert !this._emptyCropland.isEmpty();
         return new DoToClosestBlockTask(
            blockPos -> new InteractWithBlockTask(new ItemTarget(this._cropSeed, 1), Direction.UP, blockPos.below(), true),
            pos -> this._emptyCropland.stream().min(StlHelper.compareValues(block -> BlockPosVer.getSquaredDistance(block, pos))),
            this._emptyCropland::contains,
            Blocks.FARMLAND
         );
      }

      Predicate<BlockPos> validCrop = blockPos -> {
         if (!this._canBreak.test(blockPos)) {
            return false;
         } else if (mod.getModSettings().shouldReplantCrops() && !this.isMature(mod, blockPos)) {
            return false;
         } else {
            return mod.getWorld().getBlockState(blockPos).getBlock() == Blocks.WHEAT ? this.isMature(mod, blockPos) : true;
         }
      };
      if (this.isInWrongDimension(mod) && !mod.getBlockScanner().anyFound(validCrop, this._cropBlock)) {
         return this.getToCorrectDimensionTask(mod);
      }

      this.setDebugState("Breaking crops.");
      return new DoToClosestBlockTask(blockPos -> {
         this._emptyCropland.add(blockPos);
         return new DestroyBlockTask(blockPos);
      }, validCrop, this._cropBlock);
   }

   @Override
   protected void onResourceStop(AltoClef mod, Task interruptTask) {
   }

   @Override
   public boolean isFinished() {
      return this.shouldReplantNow(AltoClef.getInstance()) ? false : super.isFinished();
   }

   private boolean shouldReplantNow(AltoClef mod) {
      return mod.getModSettings().shouldReplantCrops() && this.hasEmptyCrops(mod) && mod.getItemStorage().hasItem(this._cropSeed);
   }

   private boolean hasEmptyCrops(AltoClef mod) {
      for (BlockPos pos : this._emptyCropland) {
         if (this.isEmptyCrop(mod, pos)) {
            return true;
         }
      }

      return false;
   }

   private boolean isEmptyCrop(AltoClef mod, BlockPos pos) {
      return WorldHelper.isAir(pos);
   }

   @Override
   protected boolean isEqualResource(ResourceTask other) {
      return !(other instanceof CollectCropTask task)
         ? false
         : Arrays.equals(task._cropSeed, this._cropSeed) && Arrays.equals(task._cropBlock, this._cropBlock) && task._cropToCollect.equals(this._cropToCollect);
   }

   @Override
   protected String toDebugStringName() {
      return "Collecting crops: " + this._cropToCollect;
   }

   private boolean isMature(AltoClef mod, BlockPos blockPos) {
      if (mod.getChunkTracker().isChunkLoaded(blockPos) && WorldHelper.canReach(blockPos)) {
         BlockState s = mod.getWorld().getBlockState(blockPos);
         if (s.getBlock() instanceof CropBlock crop) {
            boolean mature = crop.isMaxAge(s);
            if (this._wasFullyGrown.contains(blockPos)) {
               if (!mature) {
                  this._wasFullyGrown.remove(blockPos);
               }
            } else if (mature) {
               this._wasFullyGrown.add(blockPos);
            }

            return mature;
         } else {
            return false;
         }
      } else {
         return this._wasFullyGrown.contains(blockPos);
      }
   }
}
