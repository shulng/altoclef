package adris.altoclef.tasks.construction.compound;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.tasks.InteractWithBlockTask;
import adris.altoclef.tasks.construction.ClearLiquidTask;
import adris.altoclef.tasks.construction.DestroyBlockTask;
import adris.altoclef.tasks.construction.PlaceStructureBlockTask;
import adris.altoclef.tasks.movement.GetToBlockTask;
import adris.altoclef.tasks.movement.TimeoutWanderTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.time.TimerGame;
import java.util.HashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

@Deprecated
public class ConstructNetherPortalSpeedrunTask extends Task {
   private static final Vec3i PORTALABLE_REGION_SIZE = new Vec3i(4, 6, 6);
   private static final Vec3i[] PORTALABLE_REGION_EXTRA = new Vec3i[]{new Vec3i(0, -1, 0), new Vec3i(0, -1, 1), new Vec3i(2, -1, 0), new Vec3i(2, -1, 1)};
   private static final Vec3i PORTAL_ORIGIN_RELATIVE_TO_REGION = new Vec3i(1, 0, 2);
   private static final Vec3i[] PORTAL_CONSTRUCTION_FRAME = new Vec3i[]{
      new Vec3i(1, 0, -1),
      new Vec3i(1, 1, -1),
      new Vec3i(1, 2, -1),
      new Vec3i(1, 3, -1),
      new Vec3i(0, 3, -1),
      new Vec3i(1, 0, 0),
      new Vec3i(1, 0, 1),
      new Vec3i(1, 1, 1),
      new Vec3i(1, 0, 2),
      new Vec3i(1, 1, 2),
      new Vec3i(1, 2, 2),
      new Vec3i(2, 0, 2),
      new Vec3i(0, -2, 0),
      new Vec3i(0, -2, 1)
   };
   private static final ConstructNetherPortalSpeedrunTask.LavaTarget[] PORTAL_FRAME_LAVA = new ConstructNetherPortalSpeedrunTask.LavaTarget[]{
      new ConstructNetherPortalSpeedrunTask.LavaTarget(0, 0, -1, Direction.getApproximateNearest(-1, 0, 0)),
      new ConstructNetherPortalSpeedrunTask.LavaTarget(0, 1, -1, Direction.getApproximateNearest(-1, 0, 0)),
      new ConstructNetherPortalSpeedrunTask.LavaTarget(0, 2, -1, Direction.getApproximateNearest(0, 1, 0)),
      new ConstructNetherPortalSpeedrunTask.LavaTarget(0, 0, 2, Direction.getApproximateNearest(-1, 0, 0)),
      new ConstructNetherPortalSpeedrunTask.LavaTarget(0, 1, 2, Direction.getApproximateNearest(0, 1, 0)),
      new ConstructNetherPortalSpeedrunTask.LavaTarget(0, 2, 2, Direction.getApproximateNearest(0, 1, 0)),
      new ConstructNetherPortalSpeedrunTask.LavaTarget(0, -1, 0, Direction.getApproximateNearest(0, 1, 0)),
      new ConstructNetherPortalSpeedrunTask.LavaTarget(0, -1, 1, Direction.getApproximateNearest(0, 1, 0)),
      new ConstructNetherPortalSpeedrunTask.LavaTarget(0, 3, 0, Direction.getApproximateNearest(0, 0, 1)),
      new ConstructNetherPortalSpeedrunTask.LavaTarget(0, 3, 1, Direction.getApproximateNearest(0, 0, 1))
   };
   private static final Vec3i[] PORTAL_INTERIOR = new Vec3i[]{
      new Vec3i(0, 0, 0), new Vec3i(0, 1, 0), new Vec3i(0, 2, 0), new Vec3i(0, 0, 1), new Vec3i(0, 1, 1), new Vec3i(0, 2, 1)
   };
   private static final Vec3i WATER_SOURCE_ORIGIN = new Vec3i(1, 3, 0);
   private final TimerGame lavaSearchTimer = new TimerGame(5.0);
   private final Task collectLavaTask = TaskCatalogue.getItemTask(Items.LAVA_BUCKET, 1);
   private final TimerGame placeLavaWeCanBreakAgainTimer = new TimerGame(5.0);
   private final TimerGame specialBottomCaseCloserTimer = new TimerGame(10.0);
   private final TimerGame specialBottomCaseCloserTimerForcePlace = new TimerGame(5.0);
   private BlockPos portalOrigin = null;
   private boolean isPlacingLiquid;
   private boolean portalFrameBuilt;
   private BlockPos destroyTarget = null;
   private boolean firstSearch = false;

   @Override
   protected void onStart() {
      AltoClef mod = AltoClef.getInstance();
      this.isPlacingLiquid = false;
      this.portalFrameBuilt = false;
      mod.getBehaviour().push();
      mod.getBehaviour().avoidBlockBreaking(block -> {
         if (this.portalOrigin != null) {
            for (Vec3i framePosRelative : PORTAL_CONSTRUCTION_FRAME) {
               BlockPos framePos = this.portalOrigin.offset(framePosRelative);
               if (block.equals(framePos)) {
                  return true;
               }
            }

            if (block.equals(this.portalOrigin.offset(WATER_SOURCE_ORIGIN)) && Minecraft.getInstance().level.getBlockState(block).getBlock() == Blocks.WATER) {
               return true;
            }
         }

         return false;
      });
      this.lavaSearchTimer.reset();
      this.firstSearch = true;
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      mod.getBehaviour().setAllowWalkThroughFlowingWater(false);
      if (!mod.getItemStorage().hasItem(Items.BUCKET) && !mod.getItemStorage().hasItem(Items.WATER_BUCKET) && !mod.getItemStorage().hasItem(Items.LAVA_BUCKET)) {
         this.setDebugState("Getting bucket");
         return TaskCatalogue.getItemTask(Items.BUCKET, 1);
      }

      if (!mod.getItemStorage().hasItem(Items.FLINT_AND_STEEL)) {
         this.setDebugState("Getting flint & steel");
         return TaskCatalogue.getItemTask(Items.FLINT_AND_STEEL, 1);
      }

      boolean needsToLookForPortal = this.portalOrigin == null;
      if (needsToLookForPortal) {
         if (!mod.getItemStorage().hasItem(Items.WATER_BUCKET)) {
            this.setDebugState("Getting water");
            return TaskCatalogue.getItemTask(Items.WATER_BUCKET, 1);
         }

         boolean foundSpot = false;
         if (this.firstSearch || this.lavaSearchTimer.elapsed()) {
            this.firstSearch = false;
            this.lavaSearchTimer.reset();
            Debug.logMessage("(Searching for lava lake with portalable spot nearby...)");
            BlockPos lavaPos = this.findLavaLake(mod, mod.getPlayer().blockPosition());
            if (lavaPos != null) {
               BlockPos foundPortalRegion = this.getPortalableRegion(lavaPos, mod.getPlayer().blockPosition(), new Vec3i(-1, 0, 0), PORTALABLE_REGION_SIZE, 20);
               if (foundPortalRegion == null) {
                  Debug.logWarning("Failed to find portalable region nearby. Consider increasing the search timeout range");
               } else {
                  this.portalOrigin = foundPortalRegion.offset(PORTAL_ORIGIN_RELATIVE_TO_REGION);
                  foundSpot = true;
               }
            } else {
               Debug.logMessage("(lava lake not found)");
            }
         }

         if (!foundSpot) {
            this.setDebugState("(timeout: Looking for lava lake)");
            return new TimeoutWanderTask(100.0F);
         }
      }

      if (!this.portalFrameBuilt) {
         BlockPos requiredFrame = this.getRequiredFrameLeft();
         if (requiredFrame != null) {
            this.setDebugState("Creating construction frame");
            return new PlaceStructureBlockTask(requiredFrame);
         }
      }

      if (!this.portalFrameBuilt && !this.isPlacingLiquid) {
         BlockPos toDestroy = this.getPortalRegionUnclearedBlock();
         if (toDestroy != null) {
            this.setDebugState("Clearing Portal Region");
            this.placeLavaWeCanBreakAgainTimer.reset();
            this.destroyTarget = toDestroy;
            return new DestroyBlockTask(toDestroy);
         }
      }

      if (!this.portalFrameBuilt) {
         BlockPos waterSourcePos = this.portalOrigin.offset(WATER_SOURCE_ORIGIN);
         if (Minecraft.getInstance().level.getBlockState(waterSourcePos).getBlock() != Blocks.WATER) {
            if (!mod.getItemStorage().hasItem(Items.WATER_BUCKET)) {
               this.setDebugState("Getting water");
               return TaskCatalogue.getItemTask(Items.WATER_BUCKET, 1);
            }

            this.setDebugState("Placing water: " + waterSourcePos);
            this.isPlacingLiquid = true;
            Direction placeWaterFrom = Direction.SOUTH;
            return new InteractWithBlockTask(new ItemTarget(Items.WATER_BUCKET, 1), placeWaterFrom, waterSourcePos.relative(placeWaterFrom.getOpposite()), true);
         }
      }

      for (ConstructNetherPortalSpeedrunTask.LavaTarget lavaTarget : PORTAL_FRAME_LAVA) {
         if (!lavaTarget.isSatisfied(this.portalOrigin)) {
            if (!mod.getItemStorage().hasItem(Items.LAVA_BUCKET)) {
               this.setDebugState("Getting Lava");
               this.isPlacingLiquid = true;
               return this.collectLavaTask;
            }

            if (this.placeLavaWeCanBreakAgainTimer.elapsed()) {
               this.isPlacingLiquid = false;
               this.placeLavaWeCanBreakAgainTimer.reset();
            }

            this.portalFrameBuilt = false;
            mod.getBehaviour().setAllowWalkThroughFlowingWater(lavaTarget.isBelow());
            if (lavaTarget.isBelow()) {
               BlockPos posClose = this.portalOrigin.offset(lavaTarget.where).offset(-1, 1, 0);
               if (!mod.getPlayer().blockPosition().equals(posClose)) {
                  if (!this.specialBottomCaseCloserTimer.elapsed()) {
                     this.setDebugState("Special Case: Getting near bottom lava to place it.");
                     this.specialBottomCaseCloserTimerForcePlace.reset();
                     return new GetToBlockTask(posClose, false);
                  }

                  if (this.specialBottomCaseCloserTimerForcePlace.elapsed()) {
                     this.specialBottomCaseCloserTimer.reset();
                  }
               }
            }

            this.isPlacingLiquid = true;
            this.setDebugState("Placing Obsidian");
            return lavaTarget.placeTask(this.portalOrigin, lavaTarget.isBelow());
         }
      }

      mod.getBehaviour().setAllowWalkThroughFlowingWater(false);
      this.portalFrameBuilt = true;
      BlockPos waterSourcePos = this.portalOrigin.offset(WATER_SOURCE_ORIGIN);
      BlockState waterSource = Minecraft.getInstance().level.getBlockState(waterSourcePos);
      if (waterSource.getBlock() == Blocks.WATER) {
         this.setDebugState("Removing water source");
         return new ClearLiquidTask(waterSourcePos);
      }

      for (Vec3i offs : PORTAL_INTERIOR) {
         BlockPos p = this.portalOrigin.offset(offs);
         if (!Minecraft.getInstance().level.getBlockState(p).isAir()) {
            this.setDebugState("Clearing inside of portal");
            return new DestroyBlockTask(p);
         }
      }

      this.setDebugState("Flinting and Steeling");
      return new InteractWithBlockTask(new ItemTarget(Items.FLINT_AND_STEEL, 1), Direction.UP, this.portalOrigin.below(), true);
   }

   @Override
   protected void onStop(Task interruptTask) {
      AltoClef.getInstance().getBehaviour().pop();
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof ConstructNetherPortalSpeedrunTask;
   }

   @Override
   protected String toDebugString() {
      return "Construct Nether Portal (the cool way)";
   }

   private BlockPos findLavaLake(AltoClef mod, BlockPos playerPos) {
      HashSet<BlockPos> alreadyExplored = new HashSet<>();
      double nearestSqDistance = Double.POSITIVE_INFINITY;
      BlockPos nearestLake = null;

      for (BlockPos pos : mod.getBlockScanner().getKnownLocations(Blocks.LAVA)) {
         if (!alreadyExplored.contains(pos)) {
            double sqDist = playerPos.distSqr(pos);
            if (sqDist < nearestSqDistance) {
               int depth = this.getNumberOfBlocksAdjacent(alreadyExplored, pos);
               Debug.logMessage("Found with depth " + depth);
               if (depth >= 12) {
                  nearestSqDistance = sqDist;
                  nearestLake = pos;
               }
            }
         }
      }

      return nearestLake;
   }

   private int getNumberOfBlocksAdjacent(HashSet<BlockPos> alreadyExplored, BlockPos origin) {
      if (alreadyExplored.contains(origin)) {
         return 0;
      }

      alreadyExplored.add(origin);
      BlockState s = Minecraft.getInstance().level.getBlockState(origin);
      if (s.getBlock() != Blocks.LAVA) {
         return 0;
      }

      if (!s.getFluidState().isSource()) {
         return 0;
      }

      int level = s.getFluidState().getAmount();
      if (level != 8) {
         return 0;
      }

      BlockPos[] toCheck = new BlockPos[]{origin.north(), origin.south(), origin.east(), origin.west(), origin.above(), origin.below()};
      int bonus = 0;

      for (BlockPos check : toCheck) {
         bonus += this.getNumberOfBlocksAdjacent(alreadyExplored, check);
      }

      return bonus + 1;
   }

   private BlockPos getPortalableRegion(BlockPos lava, BlockPos playerPos, Vec3i sizeOffset, Vec3i sizeAllocation, int timeoutRange) {
      Vec3i[] directions = new Vec3i[]{new Vec3i(1, 0, 0), new Vec3i(-1, 0, 0), new Vec3i(0, 0, 1), new Vec3i(0, 0, -1)};
      double minDistanceToPlayer = Double.POSITIVE_INFINITY;
      BlockPos bestPos = null;

      for (Vec3i direction : directions) {
         for (int offs = 1; offs < timeoutRange; offs++) {
            Vec3i offset = new Vec3i(direction.getX() * offs, direction.getY() * offs, direction.getZ() * offs);
            boolean found = true;

            label52:
            for (int dx = -1; dx < sizeAllocation.getX() + 1; dx++) {
               for (int dz = -1; dz < sizeAllocation.getZ() + 1; dz++) {
                  for (int dy = -1; dy < sizeAllocation.getY(); dy++) {
                     BlockPos toCheck = lava.offset(offset).offset(sizeOffset).offset(dx, dy, dz);
                     BlockState state = Minecraft.getInstance().level.getBlockState(toCheck);
                     if (state.getBlock() == Blocks.LAVA || state.getBlock() == Blocks.BEDROCK) {
                        found = false;
                        break label52;
                     }
                  }
               }
            }

            if (found) {
               BlockPos foundBoxCorner = lava.offset(offset).offset(sizeOffset);
               double sqDistance = foundBoxCorner.distSqr(playerPos);
               if (sqDistance < minDistanceToPlayer) {
                  minDistanceToPlayer = sqDistance;
                  bestPos = foundBoxCorner;
               }
               break;
            }
         }
      }

      return bestPos;
   }

   private BlockPos getPortalRegionUnclearedBlock() {
      if (this.destroyTarget != null) {
         BlockState state = Minecraft.getInstance().level.getBlockState(this.destroyTarget);
         Block block = state.getBlock();
         if (state.isAir() || block == Blocks.WATER) {
            this.destroyTarget = null;
         }
      }

      if (this.destroyTarget != null) {
         return this.destroyTarget;
      }

      for (int dx = 0; dx < PORTALABLE_REGION_SIZE.getX(); dx++) {
         for (int dz = 0; dz < PORTALABLE_REGION_SIZE.getZ(); dz++) {
            for (int dy = 0; dy < PORTALABLE_REGION_SIZE.getY(); dy++) {
               BlockPos toCheck = this.getPortalRegionCorner().offset(dx, dy, dz);
               if (this.shouldBeDestroyed(toCheck)) {
                  return toCheck;
               }
            }
         }
      }

      for (Vec3i relativeToOrigin : PORTALABLE_REGION_EXTRA) {
         BlockPos toCheck = this.portalOrigin.offset(relativeToOrigin);
         if (this.shouldBeDestroyed(toCheck)) {
            return toCheck;
         }
      }

      return null;
   }

   private boolean shouldBeDestroyed(BlockPos toCheck) {
      BlockState state = Minecraft.getInstance().level.getBlockState(toCheck);
      Block block = state.getBlock();
      if (state.isAir()) {
         return false;
      }

      if (block == Blocks.WATER) {
         return false;
      }

      Vec3i relativeToOrigin = toCheck.subtract(this.portalOrigin);
      boolean foundFrame = false;

      for (Vec3i framePos : PORTAL_CONSTRUCTION_FRAME) {
         if (framePos.equals(relativeToOrigin)) {
            return false;
         }
      }

      for (ConstructNetherPortalSpeedrunTask.LavaTarget frame : PORTAL_FRAME_LAVA) {
         if (frame.where.equals(relativeToOrigin) && (block == Blocks.LAVA || block == Blocks.OBSIDIAN)) {
            return false;
         }
      }

      return true;
   }

   private BlockPos getRequiredFrameLeft() {
      for (Vec3i framePos : PORTAL_CONSTRUCTION_FRAME) {
         BlockPos worldPos = this.portalOrigin.offset(framePos);
         if (!Minecraft.getInstance().level.getBlockState(worldPos).isRedstoneConductor(Minecraft.getInstance().level, worldPos)) {
            return worldPos;
         }
      }

      return null;
   }

   private BlockPos getPortalRegionCorner() {
      return this.portalOrigin == null ? null : this.portalOrigin.subtract(PORTAL_ORIGIN_RELATIVE_TO_REGION);
   }

   private static class LavaTarget {
      public Vec3i where;
      public Direction fromWhere;

      public LavaTarget(int dx, int dy, int dz, Direction fromWhere) {
         this.where = new Vec3i(dx, dy, dz);
         this.fromWhere = fromWhere;
      }

      public boolean isBelow() {
         return this.where.getY() == -1;
      }

      private Task placeTask(BlockPos portalOrigin, boolean below) {
         BlockPos placeAt = portalOrigin.offset(this.where);
         BlockPos placeOn = placeAt.relative(this.fromWhere.getOpposite());
         BlockState b = Minecraft.getInstance().level.getBlockState(placeAt);
         return !b.isAir() && b.getBlock() != Blocks.WATER
            ? new DestroyBlockTask(placeAt)
            : new InteractWithBlockTask(new ItemTarget(Items.LAVA_BUCKET, 1), this.fromWhere, placeOn, below);
      }

      private boolean isSatisfied(BlockPos portalOrigin) {
         Block b = Minecraft.getInstance().level.getBlockState(portalOrigin.offset(this.where)).getBlock();
         return b == Blocks.OBSIDIAN || b == Blocks.LAVA;
      }
   }
}
