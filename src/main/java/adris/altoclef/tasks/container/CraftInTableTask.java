package adris.altoclef.tasks.container;

import adris.altoclef.AltoClef;
import adris.altoclef.tasks.ResourceTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.RecipeTarget;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.Slot;
import java.util.Arrays;
import java.util.Optional;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

public class CraftInTableTask extends ResourceTask {
   private final RecipeTarget[] targets;
   private final DoCraftInTableTask craftTask;

   public CraftInTableTask(RecipeTarget[] targets) {
      super(extractItemTargets(targets));
      this.targets = targets;
      this.craftTask = new DoCraftInTableTask(this.targets);
   }

   public CraftInTableTask(RecipeTarget target, boolean collect, boolean ignoreUncataloguedSlots) {
      super(new ItemTarget(target.getOutputItem(), target.getTargetCount()));
      this.targets = new RecipeTarget[]{target};
      this.craftTask = new DoCraftInTableTask(this.targets, collect, ignoreUncataloguedSlots);
   }

   public CraftInTableTask(RecipeTarget target) {
      this(target, true, true);
   }

   private static ItemTarget[] extractItemTargets(RecipeTarget[] recipeTargets) {
      return Arrays.stream(recipeTargets).map(t -> new ItemTarget(t.getOutputItem(), t.getTargetCount())).toArray(ItemTarget[]::new);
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
      return this.craftTask;
   }

   @Override
   protected void onResourceStop(AltoClef mod, Task interruptTask) {
      ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
      if (!cursorStack.isEmpty()) {
         Optional<Slot> moveToSlot = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursorStack, false);
         moveToSlot.ifPresent(slot -> mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP));
         if (ItemHelper.canThrowAwayStack(mod, cursorStack)) {
            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
         }

         Optional<Slot> garbageSlot = StorageHelper.getGarbageSlot(mod);
         garbageSlot.ifPresent(slot -> mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP));
      } else {
         StorageHelper.closeScreen();
      }

      mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
   }

   @Override
   protected boolean isEqualResource(ResourceTask other) {
      return other instanceof CraftInTableTask task ? this.craftTask.isEqual(task.craftTask) : false;
   }

   @Override
   protected String toDebugStringName() {
      return this.craftTask != null ? this.craftTask.toDebugString() : null;
   }

   public RecipeTarget[] getRecipeTargets() {
      return Arrays.copyOf(this.targets, this.targets.length);
   }
}
