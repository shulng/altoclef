package adris.altoclef.tasks.slot;

import adris.altoclef.AltoClef;
import adris.altoclef.tasksystem.ITaskUsesCraftingGrid;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.CraftingTableSlot;
import adris.altoclef.util.slots.PlayerSlot;
import adris.altoclef.util.slots.Slot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

public class ReceiveCraftingOutputSlotTask extends Task implements ITaskUsesCraftingGrid {
   private final int _toTake;
   private final Slot _slot;

   public ReceiveCraftingOutputSlotTask(Slot slot, int toTake) {
      this._slot = slot;
      this._toTake = toTake;
   }

   public ReceiveCraftingOutputSlotTask(Slot slot, boolean all) {
      this(slot, all ? Integer.MAX_VALUE : 1);
   }

   private static int getCraftMultipleCount(AltoClef mod) {
      int minNonZero = Integer.MAX_VALUE;
      boolean found = false;

      for (Slot check : StorageHelper.isBigCraftingOpen() ? CraftingTableSlot.INPUT_SLOTS : PlayerSlot.CRAFT_INPUT_SLOTS) {
         ItemStack stack = StorageHelper.getItemStackInSlot(check);
         if (!stack.isEmpty()) {
            minNonZero = Math.min(stack.getCount(), minNonZero);
            found = true;
         }
      }

      return !found ? 0 : minNonZero;
   }

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      ItemStack inOutput = StorageHelper.getItemStackInSlot(this._slot);
      ItemStack cursor = StorageHelper.getItemStackInCursorSlot();
      boolean cursorSlotFree = cursor.isEmpty();
      if (!cursorSlotFree && !ItemHelper.canStackTogether(inOutput, cursor)) {
         return new EnsureFreeCursorSlotTask();
      } else {
         AltoClef mod = AltoClef.getInstance();
         int craftCount = inOutput.getCount() * getCraftMultipleCount(mod);
         int weWantToAddToInventory = this._toTake - mod.getItemStorage().getItemCountInventoryOnly(inOutput.getItem());
         boolean takeAll = weWantToAddToInventory >= craftCount;
         if (takeAll && mod.getItemStorage().getSlotThatCanFitInPlayerInventory(inOutput, true).isPresent()) {
            this.setDebugState("Quick moving output");
            mod.getSlotHandler().clickSlot(this._slot, 0, ContainerInput.QUICK_MOVE);
            return null;
         } else {
            this.setDebugState("Picking up output");
            mod.getSlotHandler().clickSlot(this._slot, 0, ContainerInput.PICKUP);
            return null;
         }
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   protected boolean isEqual(Task other) {
      return !(other instanceof ReceiveCraftingOutputSlotTask task) ? false : task._slot.equals(this._slot) && task._toTake == this._toTake;
   }

   @Override
   protected String toDebugString() {
      return "Receiving output";
   }
}
