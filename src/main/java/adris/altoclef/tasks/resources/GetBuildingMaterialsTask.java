package adris.altoclef.tasks.resources;

import adris.altoclef.AltoClef;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.MiningRequirement;
import adris.altoclef.util.helpers.StorageHelper;
import net.minecraft.world.item.Item;

public class GetBuildingMaterialsTask extends Task {
   private final int _count;

   public GetBuildingMaterialsTask(int count) {
      this._count = count;
   }

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      Item[] throwaways = AltoClef.getInstance().getModSettings().getThrowawayItems(true);
      return new MineAndCollectTask(new ItemTarget[]{new ItemTarget(throwaways, this._count)}, MiningRequirement.WOOD);
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof GetBuildingMaterialsTask task ? task._count == this._count : false;
   }

   @Override
   public boolean isFinished() {
      return StorageHelper.getBuildingMaterialCount() >= this._count;
   }

   @Override
   protected String toDebugString() {
      return "Collecting " + this._count + " building materials.";
   }
}
