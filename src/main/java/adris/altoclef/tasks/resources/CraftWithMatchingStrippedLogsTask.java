package adris.altoclef.tasks.resources;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.tasks.ResourceTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.CraftingRecipe;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.ItemHelper;
import java.util.function.Function;
import net.minecraft.world.item.Item;

public class CraftWithMatchingStrippedLogsTask extends CraftWithMatchingMaterialsTask {
   private final ItemTarget _visualTarget;
   private final Function<ItemHelper.WoodItems, Item> _getTargetItem;

   public CraftWithMatchingStrippedLogsTask(
      Item[] validTargets, Function<ItemHelper.WoodItems, Item> getTargetItem, CraftingRecipe recipe, boolean[] sameMask, int count
   ) {
      super(new ItemTarget(validTargets, count), recipe, sameMask);
      this._getTargetItem = getTargetItem;
      this._visualTarget = new ItemTarget(validTargets, count);
   }

   @Override
   protected Task getSpecificSameResourceTask(AltoClef mod, Item[] toGet) {
      for (Item strippedLogToGet : toGet) {
         Item log = ItemHelper.strippedToLogs(strippedLogToGet);
         if (mod.getItemStorage().getItemCount(log) >= 1) {
            return TaskCatalogue.getItemTask(strippedLogToGet, 1);
         }
      }

      Debug.logError("CraftWithMatchingStrippedLogs: Should never happen!");
      return null;
   }

   @Override
   protected Item getSpecificItemCorrespondingToMajorityResource(Item majority) {
      for (ItemHelper.WoodItems woodItems : ItemHelper.getWoodItems()) {
         if (woodItems.strippedLog == majority) {
            return this._getTargetItem.apply(woodItems);
         }
      }

      return null;
   }

   @Override
   protected boolean isEqualResource(ResourceTask other) {
      return other instanceof CraftWithMatchingStrippedLogsTask task ? task._visualTarget.equals(this._visualTarget) : false;
   }

   @Override
   protected String toDebugStringName() {
      return "Getting: " + this._visualTarget;
   }

   @Override
   protected boolean shouldAvoidPickingUp(AltoClef mod) {
      return false;
   }
}
