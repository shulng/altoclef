package adris.altoclef.util.helpers;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.util.slots.Slot;
import baritone.api.BaritoneAPI;
import baritone.api.utils.IPlayerContext;
import baritone.api.utils.RayTraceUtils;
import baritone.api.utils.Rotation;
import baritone.api.utils.RotationUtils;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public interface LookHelper {
   static Optional<Rotation> getReach(BlockPos target, Direction side) {
      IPlayerContext context = BaritoneAPI.getProvider().getPrimaryBaritone().getPlayerContext();
      Optional<Rotation> reachableRotation;
      if (side == null) {
         reachableRotation = RotationUtils.reachable(context.player(), target, context.playerController().getBlockReachDistance());
      } else {
         Vec3i sideVector = side.getStep();
         Vec3 centerOffset = new Vec3(0.5 + sideVector.getX() * 0.5, 0.5 + sideVector.getY() * 0.5, 0.5 + sideVector.getZ() * 0.5);
         Vec3 sidePoint = centerOffset.add(target.getX(), target.getY(), target.getZ());
         reachableRotation = RotationUtils.reachableOffset(context.player(), target, sidePoint, context.playerController().getBlockReachDistance(), false);
         if (reachableRotation.isPresent()) {
            Vec3 cameraPos = context.player().getEyePosition(1.0F);
            Vec3 vecToPlayerPos = cameraPos.subtract(sidePoint);
            double dotProduct = vecToPlayerPos.normalize().dot(new Vec3(sideVector.getX(), sideVector.getY(), sideVector.getZ()));
            if (dotProduct < 0.0) {
               return Optional.empty();
            }
         }
      }

      return reachableRotation;
   }

   static Optional<Rotation> getReach(BlockPos target) {
      Debug.logInternal("Target: " + target);
      return getReach(target, null);
   }

   static EntityHitResult raycast(Entity from, Entity to, double reachDistance) {
      Vec3 start = getCameraPos(from);
      Vec3 end = getCameraPos(to);
      Vec3 direction = end.subtract(start).normalize().scale(reachDistance);
      AABB box = to.getBoundingBox();
      return ProjectileUtil.getEntityHitResult(from, start, start.add(direction), box, entity -> entity.equals(to), 0.0);
   }

   static boolean seesPlayer(Entity entity, Entity player, double maxRange, Vec3 entityOffset, Vec3 playerOffset) {
      return seesPlayerOffset(entity, player, maxRange, entityOffset, playerOffset)
         || seesPlayerOffset(entity, player, maxRange, entityOffset, playerOffset.add(0.0, -1.0, 0.0));
   }

   static boolean seesPlayer(Entity entity, Entity player, double maxRange) {
      return seesPlayer(entity, player, maxRange, new Vec3(0.0, 0.0, 0.0), new Vec3(0.0, 0.0, 0.0));
   }

   static boolean cleanLineOfSight(Entity entity, Vec3 start, Vec3 end, double maxRange) {
      HitResult result = raycast(entity, start, end, maxRange);
      return result.getType() == Type.MISS;
   }

   static boolean cleanLineOfSight(Entity entity, Vec3 end, double maxRange) {
      Vec3 start = getCameraPos(entity);
      return cleanLineOfSight(entity, start, end, maxRange);
   }

   static boolean cleanLineOfSight(Vec3 end, double maxRange) {
      Minecraft minecraftClient = Minecraft.getInstance();
      Player playerEntity = minecraftClient.player;
      return cleanLineOfSight(playerEntity, end, maxRange);
   }

   static boolean cleanLineOfSight(Entity entity, BlockPos block, double maxRange) {
      Vec3 targetPosition = WorldHelper.toVec3d(block);
      BlockHitResult hitResult = raycast(entity, getCameraPos(entity), targetPosition, maxRange);
      if (hitResult == null) {
         return true;
      }

      return switch (hitResult.getType()) {
         case MISS -> true;
         case BLOCK -> hitResult.getBlockPos().equals(block);
         case ENTITY -> false;
         default -> throw new MatchException(null, null);
      };
   }

   static Vec3 toVec3d(Rotation rotation) throws NullPointerException {
      Objects.requireNonNull(rotation, "Rotation cannot be null");
      return calcLookDirectionFromRotation(rotation);
   }

   static Vec3 calcLookDirectionFromRotation(Rotation rotation) {
      float flatZ = Mth.cos(-rotation.getYaw() * (float) (Math.PI / 180.0) - (float) Math.PI);
      float flatX = Mth.sin(-rotation.getYaw() * (float) (Math.PI / 180.0) - (float) Math.PI);
      float pitchBase = -Mth.cos(-rotation.getPitch() * (float) (Math.PI / 180.0));
      float pitchHeight = Mth.sin(-rotation.getPitch() * (float) (Math.PI / 180.0));
      return new Vec3(flatX * pitchBase, pitchHeight, flatZ * pitchBase);
   }

   static BlockHitResult raycast(Entity entity, Vec3 start, Vec3 end, double maxRange) {
      Vec3 direction = end.subtract(start);
      if (direction.lengthSqr() > maxRange * maxRange) {
         direction = direction.normalize().scale(maxRange);
         end = start.add(direction);
      }

      Level world = entity.level();
      Fluid fluidHandling = AltoClef.getInstance().getBehaviour().getRayTracingFluidHandling();
      ClipContext context = new ClipContext(start, end, Block.COLLIDER, fluidHandling, entity);
      return world.clip(context);
   }

   static BlockHitResult raycast(Entity entity, Vec3 end, double maxRange) {
      Vec3 start = getCameraPos(entity);
      return raycast(entity, start, end, maxRange);
   }

   static Rotation getLookRotation(Entity entity) {
      float pitch = entity.getXRot();
      float yaw = entity.getYRot();
      return new Rotation(yaw, pitch);
   }

   static Rotation getLookRotation() {
      Player player = Minecraft.getInstance().player;
      return player == null ? new Rotation(0.0F, 0.0F) : getLookRotation(player);
   }

   static Vec3 getCameraPos(Entity entity) {
      boolean isPlayerSneaking = entity instanceof Player && entity.isCrouching();
      return isPlayerSneaking ? RayTraceUtils.inferSneakingEyePosition(entity) : entity.getEyePosition(1.0F);
   }

   static Vec3 getCameraPos(AltoClef mod) {
      IPlayerContext playerContext = BaritoneAPI.getProvider().getPrimaryBaritone().getPlayerContext();
      return playerContext.player().getEyePosition(1.0F);
   }

   static double getLookCloseness(Entity entity, Vec3 pos) {
      Vec3 rotDirection = entity.getViewVector(1.0F);
      Vec3 lookStart = getCameraPos(entity);
      Vec3 deltaToPos = pos.subtract(lookStart);
      Vec3 deltaDirection = deltaToPos.normalize();
      return rotDirection.dot(deltaDirection);
   }

   static boolean tryAvoidingInteractable(AltoClef mod) {
      if (isCollidingInteractable(mod)) {
         randomOrientation();
         return false;
      } else {
         return true;
      }
   }

   private static boolean seesPlayerOffset(Entity entity, Entity player, double maxRange, Vec3 offsetEntity, Vec3 offsetPlayer) {
      Vec3 entityCameraPos = getCameraPos(entity).add(offsetEntity);
      Vec3 playerCameraPos = getCameraPos(player).add(offsetPlayer);
      return cleanLineOfSight(entity, entityCameraPos, playerCameraPos, maxRange);
   }

   private static boolean isCollidingInteractable(AltoClef mod) {
      if (!(mod.getPlayer().containerMenu instanceof InventoryMenu)) {
         ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
         if (!cursorStack.isEmpty()) {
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

         return true;
      } else {
         HitResult result = Minecraft.getInstance().hitResult;
         if (result == null) {
            return false;
         } else if (result.getType() == Type.BLOCK) {
            return WorldHelper.isInteractableBlock(BlockPos.containing(result.getLocation()));
         } else if (result.getType() == Type.ENTITY && result instanceof EntityHitResult) {
            Entity entity = ((EntityHitResult)result).getEntity();
            return entity instanceof AbstractVillager;
         } else {
            return false;
         }
      }
   }

   static void randomOrientation() {
      float randomRotationX = (float)(Math.random() * 360.0);
      float randomRotationY = -90.0F + (float)(Math.random() * 180.0);
      Rotation r = new Rotation(randomRotationX, randomRotationY);
      lookAt(r);
   }

   static boolean isLookingAt(AltoClef mod, Rotation rotation) {
      return rotation.isReallyCloseTo(getLookRotation());
   }

   static boolean isLookingAt(AltoClef mod, BlockPos pos) {
      return mod.getClientBaritone().getPlayerContext().isLookingAt(pos);
   }

   static void lookAt(AltoClef mod, Rotation rotation, boolean withBaritone) {
      if (withBaritone) {
         mod.getClientBaritone().getLookBehavior().updateTarget(rotation, true);
      }

      mod.getPlayer().setYRot(rotation.getYaw());
      mod.getPlayer().setXRot(rotation.getPitch());
   }

   static void lookAt(Rotation rotation) {
      AltoClef.getInstance().getClientBaritone().getLookBehavior().updateTarget(rotation, true);
      LocalPlayer player = AltoClef.getInstance().getPlayer();
      player.setYRot(rotation.getYaw());
      player.setXRot(rotation.getPitch());
   }

   static void lookAt(AltoClef mod, Vec3 toLook, boolean withBaritone) {
      if (mod != null && toLook != null) {
         Rotation targetRotation = getLookRotation(mod, toLook);
         lookAt(mod, targetRotation, withBaritone);
      } else {
         throw new IllegalArgumentException("mod and toLook cannot be null");
      }
   }

   static void lookAt(AltoClef mod, Vec3 toLook) {
      if (mod != null && toLook != null) {
         Rotation targetRotation = getLookRotation(mod, toLook);
         lookAt(mod, targetRotation, true);
      } else {
         throw new IllegalArgumentException("mod and toLook cannot be null");
      }
   }

   static void lookAt(AltoClef mod, BlockPos toLook, Direction side, boolean withBaritone) {
      double centerX = toLook.getX() + 0.5;
      double centerY = toLook.getY() + 0.5;
      double centerZ = toLook.getZ() + 0.5;
      if (side != null) {
         double offsetX = side.getStep().getX() * 0.5;
         double offsetY = side.getStep().getY() * 0.5;
         double offsetZ = side.getStep().getZ() * 0.5;
         centerX += offsetX;
         centerY += offsetY;
         centerZ += offsetZ;
      }

      Vec3 target = new Vec3(centerX, centerY, centerZ);
      lookAt(mod, target, withBaritone);
   }

   static void lookAt(AltoClef mod, BlockPos toLook, Direction side) {
      double centerX = toLook.getX() + 0.5;
      double centerY = toLook.getY() + 0.5;
      double centerZ = toLook.getZ() + 0.5;
      if (side != null) {
         double offsetX = side.getStep().getX() * 0.5;
         double offsetY = side.getStep().getY() * 0.5;
         double offsetZ = side.getStep().getZ() * 0.5;
         centerX += offsetX;
         centerY += offsetY;
         centerZ += offsetZ;
      }

      Vec3 target = new Vec3(centerX, centerY, centerZ);
      lookAt(mod, target, true);
   }

   static void lookAt(AltoClef mod, BlockPos toLook, boolean withBaritone) {
      lookAt(mod, toLook, null, withBaritone);
   }

   static void lookAt(AltoClef mod, BlockPos toLook) {
      lookAt(mod, toLook, null, true);
   }

   static Rotation getLookRotation(AltoClef mod, Vec3 toLook) {
      Vec3 playerHead = mod.getClientBaritone().getPlayerContext().playerHead();
      Rotation playerRotations = mod.getClientBaritone().getPlayerContext().playerRotations();
      return RotationUtils.calcRotationFromVec3d(playerHead, toLook, playerRotations);
   }

   static Rotation getLookRotation(AltoClef mod, BlockPos toLook) {
      Vec3 targetPosition = WorldHelper.toVec3d(toLook);
      return getLookRotation(mod, targetPosition);
   }
}
