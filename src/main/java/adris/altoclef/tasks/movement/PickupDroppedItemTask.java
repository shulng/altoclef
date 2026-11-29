package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.multiversion.versionedfields.Blocks;
import adris.altoclef.tasks.AbstractDoToClosestObjectTask;
import adris.altoclef.tasks.resources.SatisfyMiningRequirementTask;
import adris.altoclef.tasks.slot.EnsureFreeInventorySlotTask;
import adris.altoclef.tasksystem.ITaskRequiresGrounded;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.MiningRequirement;
import adris.altoclef.util.helpers.StlHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.progresscheck.MovementProgressChecker;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.phys.Vec3;

public class PickupDroppedItemTask extends AbstractDoToClosestObjectTask<ItemEntity> implements ITaskRequiresGrounded {
   private static final Task getPickaxeFirstTask = new SatisfyMiningRequirementTask(MiningRequirement.STONE);
   private static boolean isGettingPickaxeFirstFlag = false;
   private final TimeoutWanderTask wanderTask = new TimeoutWanderTask(5.0F, true);
   private final MovementProgressChecker stuckCheck = new MovementProgressChecker();
   private final MovementProgressChecker progressChecker = new MovementProgressChecker();
   private final ItemTarget[] itemTargets;
   private final Set<ItemEntity> _blacklist = new HashSet<>();
   private final boolean _freeInventoryIfFull;
   Block[] annoyingBlocks = new Block[]{
      Blocks.VINE,
      Blocks.NETHER_SPROUTS,
      Blocks.CAVE_VINES,
      Blocks.CAVE_VINES_PLANT,
      Blocks.TWISTING_VINES,
      Blocks.TWISTING_VINES_PLANT,
      Blocks.WEEPING_VINES_PLANT,
      Blocks.LADDER,
      Blocks.BIG_DRIPLEAF,
      Blocks.BIG_DRIPLEAF_STEM,
      Blocks.SMALL_DRIPLEAF,
      Blocks.TALL_GRASS,
      Blocks.SHORT_GRASS
   };
   private Task unstuckTask = null;
   private AltoClef _mod;
   private boolean _collectingPickaxeForThisResource = false;
   private ItemEntity _currentDrop = null;

   public PickupDroppedItemTask(ItemTarget[] itemTargets, boolean freeInventoryIfFull) {
      this.itemTargets = itemTargets;
      this._freeInventoryIfFull = freeInventoryIfFull;
   }

   public PickupDroppedItemTask(ItemTarget target, boolean freeInventoryIfFull) {
      this(new ItemTarget[]{target}, freeInventoryIfFull);
   }

   public PickupDroppedItemTask(Item item, int targetCount, boolean freeInventoryIfFull) {
      this(new ItemTarget(item, targetCount), freeInventoryIfFull);
   }

   public PickupDroppedItemTask(Item item, int targetCount) {
      this(item, targetCount, true);
   }

   private static BlockPos[] generateSides(BlockPos pos) {
      return new BlockPos[]{
         pos.offset(1, 0, 0), pos.offset(-1, 0, 0), pos.offset(0, 0, 1), pos.offset(0, 0, -1), pos.offset(1, 0, -1), pos.offset(1, 0, 1), pos.offset(-1, 0, -1), pos.offset(-1, 0, 1)
      };
   }

   public static boolean isIsGettingPickaxeFirst(AltoClef mod) {
      return isGettingPickaxeFirstFlag && mod.getModSettings().shouldCollectPickaxeFirst();
   }

   private boolean isAnnoying(AltoClef mod, BlockPos pos) {
      if (this.annoyingBlocks != null) {
         Block[] var3 = this.annoyingBlocks;
         int var4 = var3.length;
         byte var5 = 0;
         if (var5 < var4) {
            Block AnnoyingBlocks = var3[var5];
            return mod.getWorld().getBlockState(pos).getBlock() == AnnoyingBlocks
               || mod.getWorld().getBlockState(pos).getBlock() instanceof DoorBlock
               || mod.getWorld().getBlockState(pos).getBlock() instanceof FenceBlock
               || mod.getWorld().getBlockState(pos).getBlock() instanceof FenceGateBlock
               || mod.getWorld().getBlockState(pos).getBlock() instanceof FlowerBlock;
         }
      }

      return false;
   }

   private BlockPos stuckInBlock(AltoClef mod) {
      BlockPos p = mod.getPlayer().blockPosition();
      if (this.isAnnoying(mod, p)) {
         return p;
      }

      if (this.isAnnoying(mod, p.above())) {
         return p.above();
      }

      BlockPos[] toCheck = generateSides(p);

      for (BlockPos check : toCheck) {
         if (this.isAnnoying(mod, check)) {
            return check;
         }
      }

      BlockPos[] toCheckHigh = generateSides(p.above());

      for (BlockPos check : toCheckHigh) {
         if (this.isAnnoying(mod, check)) {
            return check;
         }
      }

      return null;
   }

   private Task getFenceUnstuckTask() {
      return new SafeRandomShimmyTask();
   }

   public boolean isCollectingPickaxeForThis() {
      return this._collectingPickaxeForThisResource;
   }

   @Override
   protected void onStart() {
      this.wanderTask.reset();
      this.progressChecker.reset();
      this.stuckCheck.reset();
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   protected Task onTick() {
      if (this.wanderTask.isActive() && !this.wanderTask.isFinished()) {
         this.setDebugState("Wandering.");
         return this.wanderTask;
      }

      AltoClef mod = AltoClef.getInstance();
      if (mod.getClientBaritone().getPathingBehavior().isPathing()) {
         this.progressChecker.reset();
      }

      if (this.unstuckTask != null && this.unstuckTask.isActive() && !this.unstuckTask.isFinished() && this.stuckInBlock(mod) != null) {
         this.setDebugState("Getting unstuck from block.");
         this.stuckCheck.reset();
         mod.getClientBaritone().getCustomGoalProcess().onLostControl();
         mod.getClientBaritone().getExploreProcess().onLostControl();
         return this.unstuckTask;
      }

      if (!this.progressChecker.check(mod) || !this.stuckCheck.check(mod)) {
         BlockPos blockStuck = this.stuckInBlock(mod);
         if (blockStuck != null) {
            this.unstuckTask = this.getFenceUnstuckTask();
            return this.unstuckTask;
         }

         this.stuckCheck.reset();
      }

      this._mod = mod;
      if (isIsGettingPickaxeFirst(mod) && this._collectingPickaxeForThisResource && !StorageHelper.miningRequirementMetInventory(MiningRequirement.STONE)) {
         this.progressChecker.reset();
         this.setDebugState("Collecting pickaxe first");
         return getPickaxeFirstTask;
      }

      if (StorageHelper.miningRequirementMetInventory(MiningRequirement.STONE)) {
         isGettingPickaxeFirstFlag = false;
      }

      this._collectingPickaxeForThisResource = false;
      if (!this.progressChecker.check(mod)) {
         mod.getClientBaritone().getPathingBehavior().forceCancel();
         if (this._currentDrop != null && !this._currentDrop.getItem().isEmpty()) {
            if (!isGettingPickaxeFirstFlag
               && mod.getModSettings().shouldCollectPickaxeFirst()
               && !StorageHelper.miningRequirementMetInventory(MiningRequirement.STONE)) {
               Debug.logMessage("Failed to pick up drop, will try to collect a stone pickaxe first and try again!");
               this._collectingPickaxeForThisResource = true;
               isGettingPickaxeFirstFlag = true;
               return getPickaxeFirstTask;
            }

            Debug.logMessage(StlHelper.toString(this._blacklist, element -> element == null ? "(null)" : element.getItem().getItem().getDescriptionId()));
            Debug.logMessage("Failed to pick up drop, suggesting it's unreachable.");
            this._blacklist.add(this._currentDrop);
            mod.getEntityTracker().requestEntityUnreachable(this._currentDrop);
            return this.wanderTask;
         }
      }

      return super.onTick();
   }

   @Override
   protected boolean isEqual(Task other) {
      return !(other instanceof PickupDroppedItemTask task)
         ? false
         : Arrays.equals(task.itemTargets, this.itemTargets) && task._freeInventoryIfFull == this._freeInventoryIfFull;
   }

   @Override
   protected String toDebugString() {
      StringBuilder result = new StringBuilder();
      result.append("Pickup Dropped Items: [");
      int c = 0;

      for (ItemTarget target : this.itemTargets) {
         result.append(target.toString());
         if (++c != this.itemTargets.length) {
            result.append(", ");
         }
      }

      result.append("]");
      return result.toString();
   }

   protected Vec3 getPos(AltoClef mod, ItemEntity obj) {
      if (!obj.onGround() && !obj.isInWater()) {
         BlockPos p = obj.blockPosition();
         return !WorldHelper.isSolidBlock(p.below(3)) ? obj.position().subtract(0.0, 2.0, 0.0) : obj.position().subtract(0.0, 1.0, 0.0);
      } else {
         return obj.position();
      }
   }

   @Override
   protected Optional<ItemEntity> getClosestTo(AltoClef mod, Vec3 pos) {
      return mod.getEntityTracker().getClosestItemDrop(pos, this.itemTargets);
   }

   @Override
   protected Vec3 getOriginPos(AltoClef mod) {
      return mod.getPlayer().position();
   }

   protected Task getGoalTask(ItemEntity itemEntity) {
      if (!itemEntity.equals(this._currentDrop)) {
         this._currentDrop = itemEntity;
         this.progressChecker.reset();
         if (isGettingPickaxeFirstFlag && this._collectingPickaxeForThisResource) {
            Debug.logMessage("New goal, no longer collecting a pickaxe.");
            this._collectingPickaxeForThisResource = false;
            isGettingPickaxeFirstFlag = false;
         }
      }

      boolean touching = this._mod.getEntityTracker().isCollidingWithPlayer(itemEntity);
      return touching && this._freeInventoryIfFull && this._mod.getItemStorage().getSlotsThatCanFitInPlayerInventory(itemEntity.getItem(), false).isEmpty()
         ? new EnsureFreeInventorySlotTask()
         : new GetToEntityTask(itemEntity);
   }

   protected boolean isValid(AltoClef mod, ItemEntity obj) {
      return obj.isAlive() && !this._blacklist.contains(obj);
   }
}
