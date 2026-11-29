package adris.altoclef.tasks;

import adris.altoclef.AltoClef;
import adris.altoclef.BotBehaviour;
import adris.altoclef.multiversion.blockpos.BlockPosVer;
import adris.altoclef.tasks.container.PickupFromContainerTask;
import adris.altoclef.tasks.movement.DefaultGoToDimensionTask;
import adris.altoclef.tasks.movement.PickupDroppedItemTask;
import adris.altoclef.tasks.resources.MineAndCollectTask;
import adris.altoclef.tasks.slot.EnsureFreePlayerCraftingGridTask;
import adris.altoclef.tasks.slot.MoveInaccessibleItemToInventoryTask;
import adris.altoclef.tasksystem.ITaskCanForce;
import adris.altoclef.tasksystem.ITaskUsesCraftingGrid;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.trackers.storage.ContainerCache;
import adris.altoclef.util.Dimension;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.MiningRequirement;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StlHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.slots.PlayerSlot;
import adris.altoclef.util.slots.Slot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.apache.commons.lang3.ArrayUtils;

public abstract class ResourceTask extends Task implements ITaskCanForce {
   protected final ItemTarget[] itemTargets;
   private final PickupDroppedItemTask pickupTask;
   private final EnsureFreePlayerCraftingGridTask ensureFreeCraftingGridTask = new EnsureFreePlayerCraftingGridTask();
   private ContainerCache currentContainer;
   private Block[] mineIfPresent = null;
   private boolean forceDimension = false;
   private boolean allowContainers = false;
   private Dimension targetDimension;
   private BlockPos mineLastClosest = null;

   public ResourceTask(ItemTarget[] itemTargets) {
      this.itemTargets = itemTargets;
      this.pickupTask = new PickupDroppedItemTask(this.itemTargets, true);
   }

   public ResourceTask(ItemTarget target) {
      this(new ItemTarget[]{target});
   }

   public ResourceTask(Item item, int targetCount) {
      this(new ItemTarget(item, targetCount));
   }

   @Override
   public boolean isFinished() {
      return StorageHelper.itemTargetsMetInventoryNoCursor(this.itemTargets);
   }

   @Override
   public boolean shouldForce(Task interruptingCandidate) {
      return StorageHelper.itemTargetsMetInventory(this.itemTargets)
         && !this.isFinished()
         && Arrays.stream(this.itemTargets).anyMatch(target -> target.matches(StorageHelper.getItemStackInCursorSlot().getItem()));
   }

   @Override
   protected void onStart() {
      BotBehaviour botBehaviour = AltoClef.getInstance().getBehaviour();
      botBehaviour.push();
      botBehaviour.addProtectedItems(ItemTarget.getMatches(this.itemTargets));
      this.onResourceStart(AltoClef.getInstance());
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (!this.thisOrChildSatisfies(task -> task instanceof ITaskUsesCraftingGrid) || this.ensureFreeCraftingGridTask.isActive()) {
         for (ItemTarget target : this.itemTargets) {
            if (StorageHelper.isItemInaccessibleToContainer(mod, target)) {
               this.setDebugState("Moving from SPECIAL inventory slot");
               return new MoveInaccessibleItemToInventoryTask(target);
            }
         }
      }

      if (StorageHelper.itemTargetsMetInventory(this.itemTargets)
         && Arrays.stream(this.itemTargets).anyMatch(target -> target.matches(StorageHelper.getItemStackInCursorSlot().getItem()))) {
         this.setDebugState("Moving from cursor");
         Optional<Slot> moveTo = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(StorageHelper.getItemStackInCursorSlot(), false);
         if (moveTo.isPresent()) {
            mod.getSlotHandler().clickSlot(moveTo.get(), 0, ContainerInput.PICKUP);
            return null;
         } else if (ItemHelper.canThrowAwayStack(mod, StorageHelper.getItemStackInCursorSlot())) {
            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
            return null;
         } else {
            Optional<Slot> garbage = StorageHelper.getGarbageSlot(mod);
            if (garbage.isPresent()) {
               mod.getSlotHandler().clickSlot(garbage.get(), 0, ContainerInput.PICKUP);
               return null;
            } else {
               mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
               return null;
            }
         }
      } else {
         if (!this.shouldAvoidPickingUp(mod) && mod.getEntityTracker().itemDropped(this.itemTargets)) {
            if (PickupDroppedItemTask.isIsGettingPickaxeFirst(mod)) {
               if (this.pickupTask.isCollectingPickaxeForThis()) {
                  this.setDebugState("Picking up (pickaxe first!)");
                  return this.pickupTask;
               }

               Optional<ItemEntity> closest = mod.getEntityTracker().getClosestItemDrop(mod.getPlayer().position(), this.itemTargets);
               if (closest.isPresent() && !closest.get().closerThan(mod.getPlayer(), 10.0)) {
                  return this.onResourceTick(mod);
               }
            }

            double range = this.getPickupRange(mod);
            Optional<ItemEntity> closest = mod.getEntityTracker().getClosestItemDrop(mod.getPlayer().position(), this.itemTargets);
            if (range < 0.0
               || closest.isPresent() && closest.get().closerThan(mod.getPlayer(), range)
               || this.pickupTask.isActive() && !this.pickupTask.isFinished()) {
               this.setDebugState("Picking up");
               return this.pickupTask;
            }
         }

         if (this.currentContainer == null && this.allowContainers) {
            List<ContainerCache> containersWithItem = mod.getItemStorage()
               .getContainersWithItem(
                  Arrays.stream(this.itemTargets)
                     .reduce(new Item[0], (items, target) -> (Item[])ArrayUtils.addAll(items, target.getMatches()), ArrayUtils::addAll)
               );
            if (!containersWithItem.isEmpty()) {
               ContainerCache closest = containersWithItem.stream()
                  .min(StlHelper.compareValues(container -> BlockPosVer.getSquaredDistance(container.getBlockPos(), mod.getPlayer().position())))
                  .get();
               if (closest.getBlockPos().closerToCenterThan(mod.getPlayer().position(), mod.getModSettings().getResourceChestLocateRange())) {
                  this.currentContainer = closest;
               }
            }
         }

         if (this.currentContainer != null) {
            Optional<ContainerCache> container = mod.getItemStorage().getContainerAtPosition(this.currentContainer.getBlockPos());
            if (container.isPresent()) {
               if (!Arrays.stream(this.itemTargets).noneMatch(target -> container.get().hasItem(target.getMatches()))) {
                  this.setDebugState("Picking up from container");
                  return new PickupFromContainerTask(this.currentContainer.getBlockPos(), this.itemTargets);
               }

               this.currentContainer = null;
            } else {
               this.currentContainer = null;
            }
         }

         if (this.mineIfPresent != null) {
            ArrayList<Block> satisfiedReqs = new ArrayList<>(Arrays.asList(this.mineIfPresent));
            satisfiedReqs.removeIf(block -> !StorageHelper.miningRequirementMet(MiningRequirement.getMinimumRequirementForBlock(block)));
            if (!satisfiedReqs.isEmpty() && mod.getBlockScanner().anyFound(satisfiedReqs.toArray(Block[]::new))) {
               Optional<BlockPos> closest = mod.getBlockScanner().getNearestBlock(this.mineIfPresent);
               if (closest.isPresent() && closest.get().closerToCenterThan(mod.getPlayer().position(), mod.getModSettings().getResourceMineRange())) {
                  this.mineLastClosest = closest.get();
               }

               if (this.mineLastClosest != null
                  && this.mineLastClosest.closerToCenterThan(mod.getPlayer().position(), mod.getModSettings().getResourceMineRange() * 1.5 + 20.0)) {
                  return new MineAndCollectTask(this.itemTargets, this.mineIfPresent, MiningRequirement.HAND);
               }
            }
         }

         if (StorageHelper.isPlayerInventoryOpen()
            && (!this.thisOrChildSatisfies(task -> task instanceof ITaskUsesCraftingGrid) || this.ensureFreeCraftingGridTask.isActive())) {
            for (Slot slot : PlayerSlot.CRAFT_INPUT_SLOTS) {
               if (!StorageHelper.getItemStackInSlot(slot).isEmpty()) {
                  return this.ensureFreeCraftingGridTask;
               }
            }
         }

         return this.onResourceTick(mod);
      }
   }

   protected double getPickupRange(AltoClef mod) {
      return mod.getModSettings().getResourcePickupRange();
   }

   @Override
   protected void onStop(Task interruptTask) {
      AltoClef.getInstance().getBehaviour().pop();
      this.onResourceStop(AltoClef.getInstance(), interruptTask);
   }

   @Override
   protected boolean isEqual(Task other) {
      if (other instanceof ResourceTask t) {
         return !this.isEqualResource(t) ? false : Arrays.equals(t.itemTargets, this.itemTargets);
      } else {
         return false;
      }
   }

   @Override
   protected String toDebugString() {
      StringBuilder result = new StringBuilder();
      result.append(this.toDebugStringName()).append(": [");
      int c = 0;
      if (this.itemTargets != null) {
         for (ItemTarget target : this.itemTargets) {
            result.append(target != null ? target.toString() : "(null)");
            if (++c != this.itemTargets.length) {
               result.append(", ");
            }
         }
      }

      result.append("]");
      return result.toString();
   }

   protected boolean isInWrongDimension(AltoClef mod) {
      return this.forceDimension ? WorldHelper.getCurrentDimension() != this.targetDimension : false;
   }

   protected Task getToCorrectDimensionTask(AltoClef mod) {
      return new DefaultGoToDimensionTask(this.targetDimension);
   }

   public ResourceTask mineIfPresent(Block[] toMine) {
      this.mineIfPresent = toMine;
      return this;
   }

   public ResourceTask forceDimension(Dimension dimension) {
      this.forceDimension = true;
      this.targetDimension = dimension;
      return this;
   }

   public void setAllowContainers(boolean value) {
      this.allowContainers = value;
   }

   public boolean getAllowContainers() {
      return this.allowContainers;
   }

   protected abstract boolean shouldAvoidPickingUp(AltoClef var1);

   protected abstract void onResourceStart(AltoClef var1);

   protected abstract Task onResourceTick(AltoClef var1);

   protected abstract void onResourceStop(AltoClef var1, Task var2);

   protected abstract boolean isEqualResource(ResourceTask var1);

   protected abstract String toDebugStringName();

   public ItemTarget[] getItemTargets() {
      return this.itemTargets;
   }
}
