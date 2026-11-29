package adris.altoclef.tasks;

import adris.altoclef.AltoClef;
import adris.altoclef.tasks.resources.CollectRecipeCataloguedResourcesTask;
import adris.altoclef.tasks.slot.ReceiveCraftingOutputSlotTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.RecipeTarget;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.PlayerSlot;
import adris.altoclef.util.slots.Slot;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class CraftInInventoryTask extends ResourceTask {
   private final RecipeTarget _target;
   private final boolean _collect;
   private final boolean _ignoreUncataloguedSlots;
   private boolean _fullCheckFailed = false;

   public CraftInInventoryTask(RecipeTarget target, boolean collect, boolean ignoreUncataloguedSlots) {
      super(new ItemTarget(target.getOutputItem(), target.getTargetCount()));
      this._target = target;
      this._collect = collect;
      this._ignoreUncataloguedSlots = ignoreUncataloguedSlots;
   }

   public CraftInInventoryTask(RecipeTarget target) {
      this(target, true, false);
   }

   @Override
   protected boolean shouldAvoidPickingUp(AltoClef mod) {
      return false;
   }

   @Override
   protected void onResourceStart(AltoClef mod) {
      this._fullCheckFailed = false;
      ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
      if (!cursorStack.isEmpty() && !StorageHelper.isBigCraftingOpen()) {
         Optional<Slot> moveTo = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursorStack, false);
         moveTo.ifPresent(slot -> mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP));
         if (ItemHelper.canThrowAwayStack(mod, cursorStack)) {
            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
         }

         Optional<Slot> garbage = StorageHelper.getGarbageSlot(mod);
         garbage.ifPresent(slot -> mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP));
         mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
      } else {
         StorageHelper.closeScreen();
      }
   }

   @Override
   protected Task onResourceTick(AltoClef mod) {
      if (StorageHelper.isPlayerInventoryOpen() && StorageHelper.getItemStackInCursorSlot().isEmpty()) {
         Item outputItem = StorageHelper.getItemStackInSlot(PlayerSlot.CRAFT_OUTPUT_SLOT).getItem();
         if (this.itemTargets != null) {
            for (ItemTarget target : this.itemTargets) {
               if (target.matches(outputItem)) {
                  return new ReceiveCraftingOutputSlotTask(PlayerSlot.CRAFT_OUTPUT_SLOT, target.getTargetCount());
               }
            }
         }
      }

      ItemTarget toGet = this.itemTargets[0];
      Item toGetItem = toGet.getMatches()[0];
      if (this._collect && !StorageHelper.hasRecipeMaterialsOrTarget(mod, this._target)) {
         this.setDebugState("Collecting materials");
         return this.collectRecipeSubTask(mod);
      } else {
         this.setDebugState("Crafting in inventory... for " + toGet);
         return mod.getModSettings().shouldUseCraftingBookToCraft()
            ? new CraftGenericWithRecipeBooksTask(this._target)
            : new CraftGenericManuallyTask(this._target);
      }
   }

   @Override
   protected void onResourceStop(AltoClef mod, Task interruptTask) {
      ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
      if (!cursorStack.isEmpty()) {
         List<Slot> moveTo = mod.getItemStorage().getSlotsThatCanFitInPlayerInventory(cursorStack, false);
         if (!moveTo.isEmpty()) {
            for (Slot MoveTo : moveTo) {
               mod.getSlotHandler().clickSlot(MoveTo, 0, ContainerInput.PICKUP);
            }
         } else {
            Optional<Slot> garbageSlot = StorageHelper.getGarbageSlot(mod);
            if (garbageSlot.isPresent()) {
               mod.getSlotHandler().clickSlot(garbageSlot.get(), 0, ContainerInput.PICKUP);
            } else {
               mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
            }
         }
      }
   }

   @Override
   protected double getPickupRange(AltoClef mod) {
      return 0.0;
   }

   @Override
   protected boolean isEqualResource(ResourceTask other) {
      if (other instanceof CraftInInventoryTask task) {
         return !task._target.equals(this._target) ? false : this.isCraftingEqual(task);
      } else {
         return false;
      }
   }

   @Override
   protected String toDebugStringName() {
      return this.toCraftingDebugStringName() + " " + this._target;
   }

   protected Task collectRecipeSubTask(AltoClef mod) {
      return new CollectRecipeCataloguedResourcesTask(this._ignoreUncataloguedSlots, this._target);
   }

   protected String toCraftingDebugStringName() {
      return "Craft 2x2 Task";
   }

   protected boolean isCraftingEqual(CraftInInventoryTask other) {
      return true;
   }

   public RecipeTarget getRecipeTarget() {
      return this._target;
   }
}
