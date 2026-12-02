package adris.altoclef.tasks.resources;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.multiversion.ToolMaterialVer;
import adris.altoclef.multiversion.item.ItemHelper;
import adris.altoclef.multiversion.blockpos.BlockPosVer;
import adris.altoclef.tasks.AbstractDoToClosestObjectTask;
import adris.altoclef.tasks.ResourceTask;
import adris.altoclef.tasks.construction.DestroyBlockTask;
import adris.altoclef.tasks.movement.PickupDroppedItemTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.MiningRequirement;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.progresscheck.MovementProgressChecker;
import adris.altoclef.util.slots.CursorSlot;
import adris.altoclef.util.slots.PlayerSlot;
import adris.altoclef.util.time.TimerGame;
import baritone.api.utils.input.Input;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import adris.altoclef.util.Tuple;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

public class MineAndCollectTask extends ResourceTask {
   private final Block[] _blocksToMine;
   private final MiningRequirement _requirement;
   private final TimerGame _cursorStackTimer = new TimerGame(3.0);
   private final MineAndCollectTask.MineOrCollectTask _subtask;

   public MineAndCollectTask(ItemTarget[] itemTargets, Block[] blocksToMine, MiningRequirement requirement) {
      super(itemTargets);
      this._requirement = requirement;
      this._blocksToMine = blocksToMine;
      this._subtask = new MineAndCollectTask.MineOrCollectTask(this._blocksToMine, this.itemTargets);
   }

   public MineAndCollectTask(ItemTarget[] blocksToMine, MiningRequirement requirement) {
      this(blocksToMine, itemTargetToBlockList(blocksToMine), requirement);
   }

   public MineAndCollectTask(ItemTarget target, Block[] blocksToMine, MiningRequirement requirement) {
      this(new ItemTarget[]{target}, blocksToMine, requirement);
   }

   public MineAndCollectTask(Item item, int count, Block[] blocksToMine, MiningRequirement requirement) {
      this(new ItemTarget(item, count), blocksToMine, requirement);
   }

   public static Block[] itemTargetToBlockList(ItemTarget[] targets) {
      List<Block> result = new ArrayList<>(targets.length);

      for (ItemTarget target : targets) {
         for (Item item : target.getMatches()) {
            Block block = Block.byItem(item);
            if (block != null && !WorldHelper.isAir(block)) {
               result.add(block);
            }
         }
      }

      return result.toArray(Block[]::new);
   }

   @Override
   protected void onResourceStart(AltoClef mod) {
      mod.getBehaviour().push();
      mod.getBehaviour().addProtectedItems(Items.WOODEN_PICKAXE, Items.STONE_PICKAXE, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE);
      this._subtask.resetSearch();
   }

   @Override
   protected boolean shouldAvoidPickingUp(AltoClef mod) {
      return true;
   }

   @Override
   protected Task onResourceTick(AltoClef mod) {
      if (!StorageHelper.miningRequirementMet(this._requirement)) {
         return new SatisfyMiningRequirementTask(this._requirement);
      }

      if (this._subtask.isMining()) {
         this.makeSureToolIsEquipped(mod);
      }

      return this._subtask.wasWandering() && this.isInWrongDimension(mod) && !mod.getBlockScanner().anyFound(this._blocksToMine)
         ? this.getToCorrectDimensionTask(mod)
         : this._subtask;
   }

   @Override
   protected void onResourceStop(AltoClef mod, Task interruptTask) {
      mod.getBehaviour().pop();
   }

   @Override
   protected boolean isEqualResource(ResourceTask other) {
      return other instanceof MineAndCollectTask task ? Arrays.equals(task._blocksToMine, this._blocksToMine) : false;
   }

   @Override
   protected String toDebugStringName() {
      return "Mine And Collect";
   }

   private void makeSureToolIsEquipped(AltoClef mod) {
      if (this._cursorStackTimer.elapsed() && !mod.getFoodChain().needsToEat()) {
         assert Minecraft.getInstance().player != null;
         ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
         if (cursorStack != null && !cursorStack.isEmpty()) {
            Item item = cursorStack.getItem();
            if (item.getDefaultInstance().isCorrectToolForDrops(mod.getWorld().getBlockState(this._subtask.miningPos()))) {
               Item currentlyEquipped = StorageHelper.getItemStackInSlot(PlayerSlot.getEquipSlot()).getItem();
               if (ItemHelper.isMiningTool(item)) {
                  if (ItemHelper.isMiningTool(currentlyEquipped)) {
                     Item swapPick = item;
                     Item currentPick = currentlyEquipped;
                     if (ToolMaterialVer.getMiningLevel(swapPick) > ToolMaterialVer.getMiningLevel(currentPick)) {
                        mod.getSlotHandler().forceEquipSlot(CursorSlot.SLOT);
                     }
                  } else {
                     mod.getSlotHandler().forceEquipSlot(CursorSlot.SLOT);
                  }
               }
            }
         }

         this._cursorStackTimer.reset();
      }
   }

   public static class MineOrCollectTask extends AbstractDoToClosestObjectTask<Object> {
      private final Block[] _blocks;
      private final ItemTarget[] _targets;
      private final Set<BlockPos> blacklist = new HashSet<>();
      private final MovementProgressChecker progressChecker = new MovementProgressChecker();
      private final TimerGame noProgressTimer = new TimerGame(12.0);
      private final TimerGame pursuitTimer = new TimerGame(3.0);
      private final Task _pickupTask;
      private double bestDistanceSqr = Double.POSITIVE_INFINITY;
      private double lastBreakingProgress = -1.0;
      private Object pursuitTarget;
      private BlockPos miningPos;

      public MineOrCollectTask(Block[] blocks, ItemTarget[] targets) {
         this._blocks = blocks;
         this._targets = targets;
         this._pickupTask = new PickupDroppedItemTask(this._targets, true);
      }

      @Override
      protected Vec3 getPos(AltoClef mod, Object obj) {
         if (obj instanceof BlockPos b) {
            return WorldHelper.toVec3d(b);
         } else if (obj instanceof ItemEntity item) {
            return item.position();
         } else {
            throw new UnsupportedOperationException(
               "Shouldn't try to get the position of object " + obj + " of type " + (obj != null ? obj.getClass().toString() : "(null object)")
            );
         }
      }

      @Override
      protected Optional<Object> getClosestTo(AltoClef mod, Vec3 pos) {
         if (this.pursuitTarget instanceof BlockPos
            && this.isStillPursuable(mod, this.pursuitTarget)
            || this.pursuitTarget != null && !this.pursuitTimer.elapsed() && this.isStillPursuable(mod, this.pursuitTarget)) {
            return Optional.of(this.pursuitTarget);
         }

         Tuple<Double, Optional<BlockPos>> closestBlock = getClosestBlock(mod, pos, this.blacklist, this._blocks);
         Tuple<Double, Optional<ItemEntity>> closestDrop = getClosestItemDrop(mod, pos, 5.0, this._targets);
         double blockSq = (Double)closestBlock.getA();
         double dropSq = (Double)closestDrop.getA();
         if (mod.getExtraBaritoneSettings().isInteractionPaused()) {
            return ((Optional)closestDrop.getB()).map(Object.class::cast);
         } else {
            return dropSq <= blockSq ? ((Optional)closestDrop.getB()).map(Object.class::cast) : ((Optional)closestBlock.getB()).map(Object.class::cast);
         }
      }

      public static Tuple<Double, Optional<ItemEntity>> getClosestItemDrop(AltoClef mod, Vec3 pos, ItemTarget... items) {
         return getClosestItemDrop(mod, pos, 10.0, items);
      }

      public static Tuple<Double, Optional<ItemEntity>> getClosestItemDrop(AltoClef mod, Vec3 pos, double distancePenalty, ItemTarget... items) {
         Optional<ItemEntity> closestDrop = Optional.empty();
         if (mod.getEntityTracker().itemDropped(items)) {
            closestDrop = mod.getEntityTracker().getClosestItemDrop(pos, items);
         }

         return new Tuple(
            closestDrop.<Double>map(itemEntity -> itemEntity.distanceToSqr(pos) + distancePenalty).orElse(Double.POSITIVE_INFINITY), closestDrop
         );
      }

      public static Tuple<Double, Optional<BlockPos>> getClosestBlock(AltoClef mod, Vec3 pos, Block... blocks) {
         return getClosestBlock(mod, pos, Set.of(), blocks);
      }

      private static Tuple<Double, Optional<BlockPos>> getClosestBlock(AltoClef mod, Vec3 pos, Set<BlockPos> blacklist, Block... blocks) {
         Optional<BlockPos> closestBlock = mod.getBlockScanner()
            .getNearestBlock(
               pos,
               check -> !blacklist.contains(check) && !mod.getBlockScanner().isUnreachable(check) && WorldHelper.canBreak(check),
               blocks
            );
         return new Tuple(closestBlock.<Double>map(blockPos -> BlockPosVer.getSquaredDistance(blockPos, pos)).orElse(Double.POSITIVE_INFINITY), closestBlock);
      }

      @Override
      protected Vec3 getOriginPos(AltoClef mod) {
         return mod.getPlayer().position();
      }

      @Override
      protected Task onTick() {
         AltoClef mod = AltoClef.getInstance();

         if (this.miningPos != null) {
            this.updateMiningProgress(mod);
            if (this.noProgressTimer.elapsed()) {
               this.abandonMiningTarget(mod, "no distance or breaking progress");
            } else if (!this.progressChecker.check(mod, this.miningPos)) {
               this.abandonMiningTarget(mod, "failed progress check");
            }
         }

         return super.onTick();
      }

      @Override
      protected Task getGoalTask(Object obj) {
         if (!obj.equals(this.pursuitTarget)) {
            this.pursuitTarget = obj;
            this.pursuitTimer.reset();
         }

         if (!(obj instanceof BlockPos newPos)) {
            if (obj instanceof ItemEntity) {
               this.miningPos = null;
               this.resetProgressTracking();
               return this._pickupTask;
            } else {
               throw new UnsupportedOperationException(
                  "Shouldn't try to get the goal from object " + obj + " of type " + (obj != null ? obj.getClass().toString() : "(null object)")
               );
            }
         } else {
            if (this.miningPos == null || !this.miningPos.equals(newPos)) {
               this.resetProgressTracking();
            }

            this.miningPos = newPos;
            return new DestroyBlockTask(this.miningPos);
         }
      }

      @Override
      protected boolean isValid(AltoClef mod, Object obj) {
         if (obj instanceof BlockPos b) {
            return !this.blacklist.contains(b)
               && !mod.getBlockScanner().isUnreachable(b)
               && mod.getBlockScanner().isBlockAtPosition(b, this._blocks)
               && WorldHelper.canBreak(b);
         } else if (!(obj instanceof ItemEntity drop)) {
            return false;
         } else {
            if (!drop.isAlive()) {
               return false;
            }

            Item item = drop.getItem().getItem();
            if (this._targets != null) {
               for (ItemTarget target : this._targets) {
                  if (target.matches(item)) {
                     return true;
                  }
               }
            }

            return false;
         }
      }

      @Override
      protected void onStart() {
         this.miningPos = null;
         this.pursuitTarget = null;
         this.resetProgressTracking();
      }

      @Override
      protected void onStop(Task interruptTask) {
      }

      @Override
      protected boolean isEqual(Task other) {
         return !(other instanceof MineAndCollectTask.MineOrCollectTask task)
            ? false
            : Arrays.equals(task._blocks, this._blocks) && Arrays.equals(task._targets, this._targets);
      }

      @Override
      protected String toDebugString() {
         return "Mining or Collecting";
      }

      public boolean isMining() {
         return this.miningPos != null;
      }

      public BlockPos miningPos() {
         return this.miningPos;
      }

      private void updateMiningProgress(AltoClef mod) {
         boolean breakingTarget = mod.getControllerExtras().isBreakingBlock()
            && this.miningPos.equals(mod.getControllerExtras().getBreakingBlockPos());
         if (breakingTarget) {
            double progress = mod.getControllerExtras().getBreakingBlockProgress();
            if (progress > this.lastBreakingProgress + 0.001) {
               this.noProgressTimer.reset();
            }

            this.lastBreakingProgress = progress;
         } else {
            double distanceSqr = mod.getPlayer().position().distanceToSqr(WorldHelper.toVec3d(this.miningPos));
            if (distanceSqr < this.bestDistanceSqr - 0.25) {
               this.bestDistanceSqr = distanceSqr;
               this.noProgressTimer.reset();
            }
         }
      }

      private void abandonMiningTarget(AltoClef mod, String reason) {
         if (this.miningPos == null) {
            return;
         }

         BlockPos failedPos = this.miningPos;
         Debug.logMessage("Failed to mine block at " + failedPos.toShortString() + " (" + reason + "). Marking it unreachable.");
         mod.getClientBaritone().getPathingBehavior().forceCancel();
         mod.getClientBaritone().getInputOverrideHandler().setInputForceState(Input.CLICK_LEFT, false);
         mod.getInputControls().release(Input.CLICK_LEFT);
         mod.getBlockScanner().requestBlockUnreachable(failedPos, 0);
         this.blacklist.add(failedPos);
         this.miningPos = null;
         this.pursuitTarget = null;
         this.resetProgressTracking();
      }

      private boolean isStillPursuable(AltoClef mod, Object obj) {
         if (obj instanceof BlockPos b) {
            return !this.blacklist.contains(b)
               && !mod.getBlockScanner().isUnreachable(b)
               && mod.getBlockScanner().isBlockAtPosition(b, this._blocks)
               && WorldHelper.canBreak(b);
         }

         if (obj instanceof ItemEntity drop) {
            if (!drop.isAlive()) {
               return false;
            }

            Item item = drop.getItem().getItem();
            if (this._targets != null) {
               for (ItemTarget target : this._targets) {
                  if (target.matches(item)) {
                     return true;
                  }
               }
            }
         }

         return false;
      }

      private void resetProgressTracking() {
         this.progressChecker.reset();
         this.noProgressTimer.reset();
         this.bestDistanceSqr = Double.POSITIVE_INFINITY;
         this.lastBreakingProgress = -1.0;
      }
   }
}
