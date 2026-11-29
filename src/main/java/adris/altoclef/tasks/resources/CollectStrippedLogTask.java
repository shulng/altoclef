package adris.altoclef.tasks.resources;

import adris.altoclef.AltoClef;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.tasks.InteractWithBlockTask;
import adris.altoclef.tasks.ResourceTask;
import adris.altoclef.tasks.movement.TimeoutWanderTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.MiningRequirement;
import adris.altoclef.util.helpers.ItemHelper;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public class CollectStrippedLogTask extends ResourceTask {
   private static final Item[] _axes = new Item[]{Items.WOODEN_AXE, Items.STONE_AXE, Items.GOLDEN_AXE, Items.IRON_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE};
   private final Item[] _strippedLogs;
   private final Item[] _strippableLogs;
   private final int _targetCount;

   public CollectStrippedLogTask(Item[] strippedLogs, Item[] strippableLogs, int count) {
      super(new ItemTarget(strippedLogs, count));
      this._strippedLogs = strippedLogs;
      this._strippableLogs = strippableLogs;
      this._targetCount = count;
   }

   public CollectStrippedLogTask(int count) {
      this(ItemHelper.STRIPPED_LOGS, ItemHelper.STRIPPABLE_LOGS, count);
   }

   public CollectStrippedLogTask(Item strippedLogs, Item strippableLogs, int count) {
      this(new Item[]{strippedLogs}, new Item[]{strippableLogs}, count);
   }

   public CollectStrippedLogTask(Item strippedLog, int count) {
      this(strippedLog, ItemHelper.strippedToLogs(strippedLog), count);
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
      if (!mod.getItemStorage().hasItem(_axes)) {
         this.setDebugState("Getting axe for stripping");
         return TaskCatalogue.getItemTask(Items.WOODEN_AXE, 1);
      }

      if (mod.getItemStorage().getItemCount(this._strippedLogs) < this._targetCount) {
         Optional<BlockPos> strippedLogBlockPos = mod.getBlockScanner().getNearestBlock(ItemHelper.itemsToBlocks(this._strippedLogs));
         if (strippedLogBlockPos.isPresent()) {
            this.setDebugState("Getting stripped log");
            return new MineAndCollectTask(new ItemTarget(this._strippedLogs), ItemHelper.itemsToBlocks(this._strippedLogs), MiningRequirement.HAND);
         }
      }

      Optional<BlockPos> strippableLogBlockPos = mod.getBlockScanner().getNearestBlock(ItemHelper.itemsToBlocks(this._strippableLogs));
      if (strippableLogBlockPos.isPresent()) {
         this.setDebugState("Stripping log");
         return new InteractWithBlockTask(new ItemTarget(_axes), strippableLogBlockPos.get());
      } else {
         this.setDebugState("Searching log");
         return new TimeoutWanderTask();
      }
   }

   @Override
   protected void onResourceStop(AltoClef mod, Task interruptTask) {
   }

   @Override
   protected boolean isEqualResource(ResourceTask other) {
      return other instanceof CollectStrippedLogTask task ? task._targetCount == this._targetCount : false;
   }

   @Override
   protected String toDebugStringName() {
      return "Collect Stripped Log";
   }
}
