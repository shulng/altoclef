package adris.altoclef.tasks.construction.compound;

import adris.altoclef.AltoClef;
import adris.altoclef.tasks.construction.DestroyBlockTask;
import adris.altoclef.tasks.construction.PlaceBlockTask;
import adris.altoclef.tasks.squashed.CataloguedResourceTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.helpers.WorldHelper;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class ConstructIronGolemTask extends Task {
   private BlockPos position;
   private boolean canBeFinished = false;

   public ConstructIronGolemTask() {
   }

   public ConstructIronGolemTask(BlockPos pos) {
      this.position = pos;
   }

   @Override
   protected void onStart() {
      AltoClef.getInstance().getBehaviour().push();
      AltoClef.getInstance().getBehaviour().addProtectedItems(Items.IRON_BLOCK, Items.CARVED_PUMPKIN);
      ((List)AltoClef.getInstance().getClientBaritoneSettings().blocksToAvoidBreaking.value).add(Blocks.IRON_BLOCK);
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (!StorageHelper.itemTargetsMetInventory(this.golemMaterials(mod))) {
         this.setDebugState("Getting materials for the iron golem");
         return new CataloguedResourceTask(this.golemMaterials(mod));
      }

      if (this.position == null) {
         for (BlockPos pos : WorldHelper.scanRegion(
            new BlockPos(mod.getPlayer().getBlockX(), 64, mod.getPlayer().getBlockZ()),
            new BlockPos(mod.getPlayer().getBlockX(), 128, mod.getPlayer().getBlockZ())
         )) {
            if (mod.getWorld().getBlockState(pos).getBlock() == Blocks.AIR) {
               this.position = pos;
               break;
            }
         }

         if (this.position == null) {
            this.position = mod.getPlayer().blockPosition();
         }
      }

      if (!WorldHelper.isBlock(this.position, Blocks.IRON_BLOCK)) {
         if (!WorldHelper.isBlock(this.position, Blocks.AIR)) {
            this.setDebugState("Destroying block in way of base iron block");
            return new DestroyBlockTask(this.position);
         } else {
            this.setDebugState("Placing the base iron block");
            return new PlaceBlockTask(this.position, Blocks.IRON_BLOCK);
         }
      } else if (!WorldHelper.isBlock(this.position.above(), Blocks.IRON_BLOCK)) {
         if (!WorldHelper.isBlock(this.position.above(), Blocks.AIR)) {
            this.setDebugState("Destroying block in way of center iron block");
            return new DestroyBlockTask(this.position.above());
         } else {
            this.setDebugState("Placing the center iron block");
            return new PlaceBlockTask(this.position.above(), Blocks.IRON_BLOCK);
         }
      } else if (!WorldHelper.isBlock(this.position.above().east(), Blocks.IRON_BLOCK)) {
         if (!WorldHelper.isBlock(this.position.above().east(), Blocks.AIR)) {
            this.setDebugState("Destroying block in way of east iron block");
            return new DestroyBlockTask(this.position.above().east());
         } else {
            this.setDebugState("Placing the east iron block");
            return new PlaceBlockTask(this.position.above().east(), Blocks.IRON_BLOCK);
         }
      } else if (!WorldHelper.isBlock(this.position.above().west(), Blocks.IRON_BLOCK)) {
         if (!WorldHelper.isBlock(this.position.above().west(), Blocks.AIR)) {
            this.setDebugState("Destroying block in way of west iron block");
            return new DestroyBlockTask(this.position.above().west());
         } else {
            this.setDebugState("Placing the west iron block");
            return new PlaceBlockTask(this.position.above().west(), Blocks.IRON_BLOCK);
         }
      } else if (!WorldHelper.isBlock(this.position.east(), Blocks.AIR)) {
         this.setDebugState("Clearing area on east side...");
         return new DestroyBlockTask(this.position.east());
      } else if (!WorldHelper.isBlock(this.position.west(), Blocks.AIR)) {
         this.setDebugState("Clearing area on west side...");
         return new DestroyBlockTask(this.position.west());
      } else if (!WorldHelper.isBlock(this.position.above(2), Blocks.AIR)) {
         this.setDebugState("Destroying block in way of pumpkin");
         return new DestroyBlockTask(this.position.above(2));
      } else {
         this.canBeFinished = true;
         this.setDebugState("Placing the pumpkin (I think)");
         return new PlaceBlockTask(this.position.above(2), Blocks.CARVED_PUMPKIN);
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
      ((List)AltoClef.getInstance().getClientBaritoneSettings().blocksToAvoidBreaking.value).remove(Blocks.IRON_BLOCK);
      AltoClef.getInstance().getBehaviour().pop();
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof ConstructIronGolemTask;
   }

   @Override
   public boolean isFinished() {
      if (this.position == null) {
         return false;
      }

      Optional<Entity> closestIronGolem = AltoClef.getInstance()
         .getEntityTracker()
         .getClosestEntity(new Vec3(this.position.getX(), this.position.getY(), this.position.getZ()), IronGolem.class);
      return closestIronGolem.isPresent() && closestIronGolem.get().blockPosition().closerThan(this.position, 2.0) && this.canBeFinished;
   }

   @Override
   protected String toDebugString() {
      return "Construct Iron Golem";
   }

   private int ironBlocksNeeded(AltoClef mod) {
      if (this.position == null) {
         return 4;
      }

      int needed = 0;
      if (mod.getWorld().getBlockState(this.position).getBlock() != Blocks.IRON_BLOCK) {
         needed++;
      }

      if (mod.getWorld().getBlockState(this.position.above().west()).getBlock() != Blocks.IRON_BLOCK) {
         needed++;
      }

      if (mod.getWorld().getBlockState(this.position.above().east()).getBlock() != Blocks.IRON_BLOCK) {
         needed++;
      }

      if (mod.getWorld().getBlockState(this.position.above()).getBlock() != Blocks.IRON_BLOCK) {
         needed++;
      }

      return needed;
   }

   private ItemTarget[] golemMaterials(AltoClef mod) {
      return this.position != null && mod.getWorld().getBlockState(this.position.above(2)).getBlock() == Blocks.CARVED_PUMPKIN
         ? new ItemTarget[]{new ItemTarget(Items.IRON_BLOCK, this.ironBlocksNeeded(mod))}
         : new ItemTarget[]{new ItemTarget(Items.IRON_BLOCK, this.ironBlocksNeeded(mod)), new ItemTarget(Items.CARVED_PUMPKIN, 1)};
   }
}
