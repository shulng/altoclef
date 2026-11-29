package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.control.InputControls;
import adris.altoclef.multiversion.DamageSourceVer;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.helpers.ConfigHelper;
import adris.altoclef.util.helpers.EntityHelper;
import adris.altoclef.util.helpers.LookHelper;
import adris.altoclef.util.helpers.MathsHelper;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.serialization.ItemDeserializer;
import adris.altoclef.util.serialization.ItemSerializer;
import baritone.Baritone;
import baritone.api.utils.IPlayerContext;
import baritone.api.utils.Rotation;
import baritone.api.utils.RotationUtils;
import baritone.api.utils.input.Input;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public class MLGBucketTask extends Task {
   private static MLGBucketTask.MLGClutchConfig _config;
   private BlockPos placedPos;
   private BlockPos movingTorwards;

   private static boolean isLava(BlockPos pos) {
      assert Minecraft.getInstance().level != null;
      return Minecraft.getInstance().level.getBlockState(pos).getBlock() == Blocks.LAVA;
   }

   private static boolean lavaWillProtect(BlockPos pos) {
      assert Minecraft.getInstance().level != null;
      BlockState state = Minecraft.getInstance().level.getBlockState(pos);
      if (state.getBlock() != Blocks.LAVA) {
         return false;
      }

      int level = state.getFluidState().getAmount();
      return level == 0 || level >= _config.lavaLevelOrGreaterWillCancelFallDamage;
   }

   private static boolean isWater(BlockPos pos) {
      assert Minecraft.getInstance().level != null;
      return Minecraft.getInstance().level.getBlockState(pos).getBlock() == Blocks.WATER;
   }

   private static boolean canTravelToInAir(BlockPos pos) {
      Entity player = Minecraft.getInstance().player;
      assert player != null;
      double verticalDist = player.position().y() - pos.getY() - 1.0;
      double verticalVelocity = -1.0 * player.getDeltaMovement().y;
      double grav = 0.08;
      double movementSpeedPerTick = _config.averageHorizontalMovementSpeedPerTick;
      double ticksToTravelSq = (-verticalVelocity + Math.sqrt(verticalVelocity * verticalVelocity + 2.0 * grav * verticalDist)) / grav;
      double maxMoveDistanceSq = movementSpeedPerTick * movementSpeedPerTick * ticksToTravelSq * ticksToTravelSq;
      double horizontalDistance = WorldHelper.distanceXZ(player.position(), WorldHelper.toVec3d(pos)) - 0.8;
      if (horizontalDistance < 0.0) {
         horizontalDistance = 0.0;
      }

      return maxMoveDistanceSq > horizontalDistance * horizontalDistance;
   }

   private static boolean isFallDeadly(BlockPos pos) {
      Player player = Minecraft.getInstance().player;
      double damage = calculateFallDamageToLandOn(pos);
      assert Minecraft.getInstance().level != null;
      Block b = Minecraft.getInstance().level.getBlockState(pos).getBlock();
      if (b == Blocks.HAY_BLOCK) {
         damage *= 0.2F;
      }

      assert player != null;
      double resultingHealth = player.getHealth() - (float)damage;
      return resultingHealth < _config.preferLavaWhenFallDropsHealthBelowThreshold;
   }

   private static double calculateFallDamageToLandOn(BlockPos pos) {
      ClientLevel world = Minecraft.getInstance().level;
      Player player = Minecraft.getInstance().player;
      assert player != null;
      double totalFallDistance = player.fallDistance + (player.getY() - pos.getY() - 1.0);
      double baseFallDamage = Mth.ceil(totalFallDistance - 3.0);
      assert world != null;
      return EntityHelper.calculateResultingPlayerDamage(player, DamageSourceVer.getFallDamageSource(world), baseFallDamage);
   }

   private static void moveLeftRight(int delta) {
      InputControls controls = AltoClef.getInstance().getInputControls();
      if (delta == 0) {
         controls.release(Input.MOVE_LEFT);
         controls.release(Input.MOVE_RIGHT);
      } else if (delta > 0) {
         controls.release(Input.MOVE_LEFT);
         controls.hold(Input.MOVE_RIGHT);
      } else {
         controls.hold(Input.MOVE_LEFT);
         controls.release(Input.MOVE_RIGHT);
      }
   }

   private static void moveForwardBack(int delta) {
      InputControls controls = AltoClef.getInstance().getInputControls();
      if (delta == 0) {
         controls.release(Input.MOVE_FORWARD);
         controls.release(Input.MOVE_BACK);
      } else if (delta > 0) {
         controls.hold(Input.MOVE_FORWARD);
         controls.release(Input.MOVE_BACK);
      } else {
         controls.release(Input.MOVE_FORWARD);
         controls.hold(Input.MOVE_BACK);
      }
   }

   private Task onTickInternal(AltoClef mod, BlockPos oldMovingTorwards) {
      Optional<BlockPos> willLandOn = this.getBlockWeWillLandOn(mod);
      Optional<BlockPos> bestClutchPos = this.getBestConeClutchBlock(mod, oldMovingTorwards);
      if (bestClutchPos.isPresent()) {
         this.movingTorwards = bestClutchPos.get();
         if (!this.movingTorwards.equals(oldMovingTorwards)) {
            if (oldMovingTorwards == null) {
               Debug.logMessage("(NEW clutch target: " + this.movingTorwards + ")");
            } else {
               Debug.logMessage("(changed clutch target: " + this.movingTorwards + ")");
            }
         }
      } else if (oldMovingTorwards != null) {
         Debug.logMessage("(LOST clutch position!)");
      }

      if (willLandOn.isPresent()) {
         this.handleJumpForLand(mod, willLandOn.get());
         return this.placeMLGBucketTask(mod, willLandOn.get());
      } else {
         this.setDebugState("Wait for it...");
         mod.getInputControls().release(Input.JUMP);
         return null;
      }
   }

   private Task placeMLGBucketTask(AltoClef mod, BlockPos toPlaceOn) {
      if (!this.hasClutchItem(mod)) {
         this.setDebugState("No clutch item");
         return null;
      }

      if (!WorldHelper.isSolidBlock(toPlaceOn)) {
         toPlaceOn = toPlaceOn.below();
      }

      BlockPos willLandIn = toPlaceOn.above();
      BlockState willLandInState = mod.getWorld().getBlockState(willLandIn);
      if (willLandInState.getBlock() == Blocks.WATER) {
         this.setDebugState("Waiting to fall into water");
         mod.getClientBaritone().getInputOverrideHandler().setInputForceState(Input.CLICK_RIGHT, false);
         return null;
      }

      IPlayerContext ctx = mod.getClientBaritone().getPlayerContext();
      Optional<Rotation> reachable = RotationUtils.reachableCenter(ctx.player(), toPlaceOn, ctx.playerController().getBlockReachDistance(), false);
      if (reachable.isPresent()) {
         this.setDebugState("Performing MLG");
         LookHelper.lookAt(reachable.get());
         boolean hasClutch = mod.getWorld().dimension() != Level.NETHER && mod.getSlotHandler().forceEquipItem(Items.WATER_BUCKET);
         if (!hasClutch && !_config.clutchItems.isEmpty()) {
            for (Item tryEquip : _config.clutchItems) {
               if (mod.getSlotHandler().forceEquipItem(tryEquip)) {
                  hasClutch = true;
                  break;
               }
            }
         }

         BlockPos[] toCheckLook = new BlockPos[]{toPlaceOn, toPlaceOn.above(), toPlaceOn.above(2)};
         if (hasClutch && Arrays.stream(toCheckLook).anyMatch(check -> mod.getClientBaritone().getPlayerContext().isLookingAt(check))) {
            Debug.logMessage("HIT: " + willLandIn);
            this.placedPos = willLandIn;
            mod.getInputControls().tryPress(Input.CLICK_RIGHT);
         } else {
            this.setDebugState("NOT LOOKING CORRECTLY!");
         }
      } else {
         this.setDebugState("Waiting to reach target block...");
      }

      return null;
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      mod.getInputControls().hold(Input.SPRINT);
      BlockPos oldMovingTorwards = this.movingTorwards != null ? this.movingTorwards : null;
      this.movingTorwards = null;
      Task result = this.onTickInternal(mod, oldMovingTorwards);
      this.handleForwardVelocity(mod, !Objects.equals(oldMovingTorwards, this.movingTorwards));
      this.handleCancellingSidewaysVelocity(mod);
      return result;
   }

   private void handleForwardVelocity(AltoClef mod, boolean newForwardTarget) {
      if (!mod.getPlayer().onGround() && this.movingTorwards != null && !WorldHelper.inRangeXZ(mod.getPlayer(), this.movingTorwards, 0.05F)) {
         Rotation look = LookHelper.getLookRotation();
         look = new Rotation(look.getYaw(), 0.0F);
         Vec3 forwardFacing = LookHelper.toVec3d(look).multiply(1.0, 0.0, 1.0).normalize();
         Vec3 delta = WorldHelper.toVec3d(this.movingTorwards).subtract(mod.getPlayer().position()).multiply(1.0, 0.0, 1.0);
         Vec3 velocity = mod.getPlayer().getDeltaMovement().multiply(1.0, 0.0, 1.0);
         Vec3 pd = delta.subtract(velocity.scale(3.0));
         double forwardStrength = pd.dot(forwardFacing);
         if (newForwardTarget) {
            LookHelper.lookAt(mod, this.movingTorwards);
         }

         Debug.logInternal("F:" + forwardStrength);
         moveForwardBack((int)Math.signum(forwardStrength));
      } else {
         moveForwardBack(0);
      }
   }

   @Override
   protected void onStart() {
      AltoClef.getInstance().getClientBaritone().getPathingBehavior().forceCancel();
      this.placedPos = null;
      AltoClef.getInstance().getPlayer().setXRot(90.0F);
   }

   private void handleJumpForLand(AltoClef mod, BlockPos willLandOn) {
      BlockPos willLandIn = WorldHelper.isSolidBlock(willLandOn) ? willLandOn.above() : willLandOn;
      BlockState s = mod.getWorld().getBlockState(willLandIn);
      if (s.getBlock() == Blocks.LAVA) {
         mod.getInputControls().hold(Input.JUMP);
      } else {
         AABB blockBounds;
         try {
            blockBounds = s.getCollisionShape(mod.getWorld(), willLandIn).bounds();
         } catch (UnsupportedOperationException ex) {
            blockBounds = AABB.unitCubeFromLowerCorner(WorldHelper.toVec3d(willLandIn));
         }

         boolean inside = mod.getPlayer().getBoundingBox().intersects(blockBounds);
         if (inside) {
            mod.getInputControls().hold(Input.JUMP);
         } else {
            mod.getInputControls().release(Input.JUMP);
         }
      }
   }

   private Optional<BlockPos> getBlockWeWillLandOn(AltoClef mod) {
      Vec3 velCheck = mod.getPlayer().getDeltaMovement().multiply(10.0, 0.0, 10.0);
      AABB b = mod.getPlayer().getBoundingBox().move(velCheck);
      Vec3 c = b.getCenter();
      Vec3[] coords = new Vec3[]{c, new Vec3(b.minX, c.y, b.minZ), new Vec3(b.maxX, c.y, b.minZ), new Vec3(b.minX, c.y, b.maxZ), new Vec3(b.maxX, c.y, b.maxZ)};
      BlockHitResult result = null;
      double bestSqDist = Double.POSITIVE_INFINITY;

      for (Vec3 rayOrigin : coords) {
         ClipContext rctx = this.castDown(rayOrigin);
         BlockHitResult hit = mod.getWorld().clip(rctx);
         if (hit.getType() == Type.BLOCK) {
            double curDis = hit.getLocation().distanceToSqr(rayOrigin);
            if (curDis < bestSqDist) {
               result = hit;
               bestSqDist = curDis;
            }
         }
      }

      return result != null && result.getType() == Type.BLOCK ? Optional.ofNullable(result.getBlockPos()) : Optional.empty();
   }

   private void handleCancellingSidewaysVelocity(AltoClef mod) {
      if (this.movingTorwards == null) {
         moveLeftRight(0);
      } else {
         Vec3 velocity = mod.getPlayer().getDeltaMovement();
         Vec3 deltaTarget = WorldHelper.toVec3d(this.movingTorwards).subtract(mod.getPlayer().position());
         Rotation look = LookHelper.getLookRotation();
         Vec3 forwardFacing = LookHelper.toVec3d(look).multiply(1.0, 0.0, 1.0).normalize();
         Vec3 rightVelocity = MathsHelper.projectOntoPlane(velocity, forwardFacing).multiply(1.0, 0.0, 1.0);
         Vec3 rightDelta = MathsHelper.projectOntoPlane(deltaTarget, forwardFacing).multiply(1.0, 0.0, 1.0);
         Vec3 pd = rightDelta.subtract(rightVelocity.scale(2.0));
         Vec3 faceRight = forwardFacing.cross(new Vec3(0.0, 1.0, 0.0));
         boolean moveRight = pd.dot(faceRight) > 0.0;
         if (moveRight) {
            moveLeftRight(1);
         } else {
            moveLeftRight(-1);
         }
      }
   }

   private Optional<BlockPos> getBestConeClutchBlock(AltoClef mod, BlockPos oldClutchTarget) {
      double pitchHalfWidth = _config.epicClutchConePitchAngle;
      double dpitchStart = pitchHalfWidth / _config.epicClutchConePitchResolution;
      MLGBucketTask.ConeClutchContext cctx = new MLGBucketTask.ConeClutchContext(mod);
      if (oldClutchTarget != null) {
         cctx.checkBlock(mod, oldClutchTarget);
      }

      for (double pitch = dpitchStart; pitch <= pitchHalfWidth; pitch += pitchHalfWidth / _config.epicClutchConePitchResolution) {
         double pitchProgress = (pitch - dpitchStart) / (pitchHalfWidth - dpitchStart);
         double yawResolution = _config.epicClutchConeYawDivisionStart
            + pitchProgress * (_config.epicClutchConeYawDivisionEnd - _config.epicClutchConeYawDivisionStart);

         for (double yaw = 0.0; yaw < 360.0; yaw += 360.0 / yawResolution) {
            ClipContext rctx = this.castCone(yaw, pitch);
            cctx.checkRay(mod, rctx);
         }
      }

      Vec3 center = mod.getPlayer().position();

      for (int dx = -2; dx <= 2; dx++) {
         for (int dz = -2; dz <= 2; dz++) {
            ClipContext ctx = this.castDown(center.add(dx, 0.0, dz));
            cctx.checkRay(mod, ctx);
         }
      }

      return Optional.ofNullable(cctx.bestBlock);
   }

   private ClipContext castDown(Vec3 origin) {
      Entity player = Minecraft.getInstance().player;
      assert player != null;
      return new ClipContext(
         origin, origin.add(0.0, -1.0 * _config.castDownDistance, 0.0), net.minecraft.world.level.ClipContext.Block.COLLIDER, Fluid.ANY, player
      );
   }

   private ClipContext castCone(double yaw, double pitch) {
      Entity player = Minecraft.getInstance().player;
      assert player != null;
      Vec3 origin = player.position();
      double dy = _config.epicClutchConeCastHeight;
      double dH = dy * Math.sin(Math.toRadians(pitch));
      double yawRad = Math.toRadians(yaw);
      double dx = dH * Math.cos(yawRad);
      double dz = dH * Math.sin(yawRad);
      Vec3 end = origin.add(dx, -1.0 * dy, dz);
      return new ClipContext(origin, end, net.minecraft.world.level.ClipContext.Block.COLLIDER, Fluid.ANY, player);
   }

   @Override
   protected void onStop(Task interruptTask) {
      Baritone baritone = AltoClef.getInstance().getClientBaritone();
      InputControls controls = AltoClef.getInstance().getInputControls();
      baritone.getPathingBehavior().forceCancel();
      this.movingTorwards = null;
      baritone.getInputOverrideHandler().setInputForceState(Input.CLICK_RIGHT, false);
      moveLeftRight(0);
      moveForwardBack(0);
      controls.release(Input.SPRINT);
      controls.release(Input.JUMP);
   }

   private boolean hasClutchItem(AltoClef mod) {
      return mod.getWorld().dimension() != Level.NETHER && mod.getItemStorage().hasItem(Items.WATER_BUCKET)
         ? true
         : _config.clutchItems.stream().anyMatch(item -> mod.getItemStorage().hasItem(item));
   }

   @Override
   public boolean isFinished() {
      LocalPlayer player = AltoClef.getInstance().getPlayer();
      return player.isSwimming() || player.isInWater() || player.onGround() || player.onClimbable();
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof MLGBucketTask;
   }

   @Override
   protected String toDebugString() {
      String result = "Epic gaemer moment";
      if (this.movingTorwards != null) {
         result = result + " (CLUTCH AT: " + this.movingTorwards + ")";
      }

      return result;
   }

   public BlockPos getWaterPlacedPos() {
      return this.placedPos;
   }

   static {
      ConfigHelper.loadConfig(
         "configs/mlg_clutch_settings.json", MLGBucketTask.MLGClutchConfig::new, MLGBucketTask.MLGClutchConfig.class, newConfig -> _config = newConfig
      );
   }

   class ConeClutchContext {
      private final boolean hasClutchItem;
      public BlockPos bestBlock = null;
      private double highestY = Double.NEGATIVE_INFINITY;
      private double closestXZ = Double.POSITIVE_INFINITY;
      private boolean bestBlockIsSafe = false;
      private boolean bestBlockIsDeadlyFall = false;
      private boolean bestBlockIsLava = false;

      public ConeClutchContext(AltoClef mod) {
         this.hasClutchItem = MLGBucketTask.this.hasClutchItem(mod);
      }

      public void checkBlock(AltoClef mod, BlockPos check) {
         if (!Objects.equals(this.bestBlock, check)) {
            if (WorldHelper.isAir(check)) {
               Debug.logMessage("(MLG Air block checked for landing, the block broke. We'll try another): " + check);
            } else {
               boolean lava = MLGBucketTask.isLava(check);
               boolean lavaWillProtect = lava && MLGBucketTask.lavaWillProtect(check);
               boolean water = MLGBucketTask.isWater(check);
               boolean isDeadlyFall = !this.hasClutchItem && MLGBucketTask.isFallDeadly(check);
               if (!this.bestBlockIsSafe || water) {
                  double height = check.getY();
                  double distSqXZ = WorldHelper.distanceXZSquared(WorldHelper.toVec3d(check), mod.getPlayer().position());
                  boolean highestSoFar = height > this.highestY;
                  boolean closestSoFar = distSqXZ < this.closestXZ;
                  if ((
                        this.bestBlock == null
                           || water && !this.bestBlockIsSafe
                           || lava && lavaWillProtect && this.bestBlockIsDeadlyFall && !this.hasClutchItem
                           || !lava && !isDeadlyFall && (closestSoFar && this.hasClutchItem && highestSoFar || this.bestBlockIsLava)
                     )
                     && MLGBucketTask.canTravelToInAir(!lava && !water ? check : check.below())) {
                     if (highestSoFar) {
                        this.highestY = height;
                     }

                     if (closestSoFar) {
                        this.closestXZ = distSqXZ;
                     }

                     this.bestBlockIsSafe = water;
                     this.bestBlockIsDeadlyFall = isDeadlyFall;
                     this.bestBlockIsLava = lava;
                     this.bestBlock = check;
                  }
               }
            }
         }
      }

      public void checkRay(AltoClef mod, ClipContext rctx) {
         BlockHitResult hit = mod.getWorld().clip(rctx);
         if (hit.getType() == Type.BLOCK) {
            BlockPos check = hit.getBlockPos();
            if (hit.getDirection().getStepY() <= 0) {
               return;
            }

            this.checkBlock(mod, check);
         }
      }
   }

   private static class MLGClutchConfig {
      public double castDownDistance = 40.0;
      public double averageHorizontalMovementSpeedPerTick = 0.25;
      public double epicClutchConeCastHeight = 40.0;
      public double epicClutchConePitchAngle = 25.0;
      public int epicClutchConePitchResolution = 8;
      public int epicClutchConeYawDivisionStart = 6;
      public int epicClutchConeYawDivisionEnd = 20;
      public int preferLavaWhenFallDropsHealthBelowThreshold = 3;
      public int lavaLevelOrGreaterWillCancelFallDamage = 5;
      @JsonSerialize(using = ItemSerializer.class)
      @JsonDeserialize(using = ItemDeserializer.class)
      public List<Item> clutchItems = List.of(Items.HAY_BLOCK, Items.TWISTING_VINES);
   }
}
