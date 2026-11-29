package adris.altoclef.tasks.resources;

import adris.altoclef.AltoClef;
import adris.altoclef.multiversion.versionedfields.Blocks;
import adris.altoclef.multiversion.versionedfields.Items;
import adris.altoclef.tasks.ResourceTask;
import adris.altoclef.tasks.construction.DestroyBlockTask;
import adris.altoclef.tasks.movement.DefaultGoToDimensionTask;
import adris.altoclef.tasks.movement.SearchChunkForBlockTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.Dimension;
import adris.altoclef.util.helpers.WorldHelper;
import net.minecraft.core.BlockPos;

public class GetSmithingTemplateTask extends ResourceTask {
   private final Task _searcher = new SearchChunkForBlockTask(Blocks.BLACKSTONE);
   private final int _count;
   private BlockPos _chestloc = null;

   public GetSmithingTemplateTask(int count) {
      super(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE, count);
      this._count = count;
   }

   @Override
   protected void onResourceStart(AltoClef mod) {
   }

   @Override
   protected Task onResourceTick(AltoClef mod) {
      if (WorldHelper.getCurrentDimension() != Dimension.NETHER) {
         this.setDebugState("Going to nether");
         return new DefaultGoToDimensionTask(Dimension.NETHER);
      }

      if (this._chestloc == null) {
         for (BlockPos pos : mod.getBlockScanner().getKnownLocations(Blocks.CHEST)) {
            if (WorldHelper.isInteractableBlock(pos)) {
               this._chestloc = pos;
               break;
            }
         }
      }

      if (this._chestloc != null) {
         this.setDebugState("Destroying Chest");
         if (WorldHelper.isInteractableBlock(this._chestloc)) {
            return new DestroyBlockTask(this._chestloc);
         }

         this._chestloc = null;

         for (BlockPos pos : mod.getBlockScanner().getKnownLocations(Blocks.CHEST)) {
            if (WorldHelper.isInteractableBlock(pos)) {
               this._chestloc = pos;
               break;
            }
         }
      }

      this.setDebugState("Searching for/Traveling around bastion");
      return this._searcher;
   }

   @Override
   protected void onResourceStop(AltoClef mod, Task interruptTask) {
   }

   @Override
   protected boolean isEqualResource(ResourceTask other) {
      return other instanceof GetSmithingTemplateTask;
   }

   @Override
   protected String toDebugStringName() {
      return "Collect " + this._count + " smithing templates";
   }

   @Override
   protected boolean shouldAvoidPickingUp(AltoClef mod) {
      return false;
   }
}
