package adris.altoclef.multiversion.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

public class EntityVer {
   public boolean isInNetherPortal(Entity entity) {
      return EntityHelper.isInNetherPortal(entity);
   }

   public int getPortalCooldown(Entity entity) {
      return entity.getPortalCooldown();
   }

   public BlockPos getLandingPos(Entity entity) {
      return entity.getBlockPosBelowThatAffectsMyMovement();
   }

   private static float getPitch(Entity player) {
      return player.getXRot();
   }

   private static float getYaw(Entity player) {
      return player.getYRot();
   }

   private static void setPitch(Entity player, float value) {
      player.setXRot(value);
   }

   private static void setYaw(Entity player, float value) {
      player.setYRot(value);
   }

   private static Vec3 getEyePos(Entity entity) {
      return entity.getEyePosition();
   }

   private static ChunkPos getChunkPos(Entity entity) {
      return entity.chunkPosition();
   }

   private static int getBlockX(Entity entity) {
      return entity.getBlockX();
   }

   private static int getBlockY(Entity entity) {
      return entity.getBlockY();
   }

   private static int getBlockZ(Entity entity) {
      return entity.getBlockZ();
   }
}
