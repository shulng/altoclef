package adris.altoclef.util.helpers;

import adris.altoclef.AltoClef;
import adris.altoclef.util.helpers.ProjectilePrediction.Impact;
import adris.altoclef.util.helpers.ProjectilePrediction.Trajectory;
import adris.altoclef.util.slots.PlayerSlot;
import adris.altoclef.util.slots.Slot;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.UseEffects;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class CombatPrediction {
   private static final int HORIZON = ProjectilePrediction.HORIZON_TICKS;
   private static final List<Action> MOVEMENTS = List.of(Action.LEFT, Action.RIGHT, Action.BACK);

   private CombatPrediction() {}

   public static Decision choose(AltoClef mod, Creeper creeper, Mob melee, Action previousAction) {
      LocalPlayer player = mod.getPlayer();
      List<Trajectory> projectiles = mod.getModSettings().isDodgeProjectiles() ? ProjectilePrediction.capture(mod) : List.of();
      List<MobThreat> mobThreats = new ArrayList<>(2);
      if (creeper != null) {
         int ticks = Math.max(1, (int)Math.ceil((1.0 - creeper.getSwelling(1.0F)) * 28.0));
         if (ticks <= HORIZON) {
            mobThreats.add(new MobThreat(creeper.position(), Vec3.ZERO, ticks, ticks, creeper.isPowered() ? 12.0 : 6.0, true));
         }
      }

      if (melee != null && (!player.isUsingItem() || player.getUseItem().is(Items.SHIELD)) && player.getAttackStrengthScale(3.0F) < 1.0F) {
         int recovery = (int)Math.ceil((1.0F - player.getAttackStrengthScale(0.0F)) * player.getCurrentItemAttackStrengthDelay());
         double reach = 1.8 + Math.max(0.0, melee.getBbWidth() - 0.6) * 0.5;
         Vec3 velocity = horizontal(melee.getKnownMovement());
         if (velocity.horizontalDistanceSqr() > 0.25 * 0.25) {
            velocity = velocity.normalize().scale(0.25);
         }

         mobThreats.add(new MobThreat(melee.position(), velocity, 2, Math.min(6, recovery - 1), reach, !melee.getMainHandItem().is(ItemTags.AXES)));
      }

      if (projectiles.isEmpty() && mobThreats.isEmpty() || !mod.getClientBaritone().getPathingBehavior().isSafeToCancel()) {
         return null;
      }

      AABB bounds = player.getBoundingBox();
      List<Vec3> staying = predictMovement(mod.getWorld(), player, Vec3.ZERO);
      List<Impact> stationaryHits = predictHits(projectiles, mobThreats, bounds, staying);
      if (stationaryHits.isEmpty()) {
         return null;
      }

      Impact first = stationaryHits.getFirst();
      Branch best = new Branch(new Decision(Action.STAY, first.source(), null), stationaryHits.size(), first.ticks());
      Shield shield = findShield(mod);
      if (shield != null) {
         Impact front = stationaryHits.stream().filter(Impact::blockable).findFirst().orElse(null);
         if (front != null) {
            Vec3 facing = horizontal(front.source().subtract(player.position())).normalize();
            List<Impact> exposed = stationaryHits.stream().filter(hit -> !hit.blockable() || hit.ticks() < shield.readyInTicks()
               || facing.dot(horizontal(hit.source().subtract(player.position())).normalize()) <= 0.0).toList();
            Branch blocking = branch(new Decision(Action.SHIELD, front.source(), shield.slot()), exposed);
            if (blocking.betterThan(best, previousAction)) {
               best = blocking;
            }
         }
      }

      if (player.onGround() && !player.isInWater() && !player.isInLava() && !player.isPassenger() && !player.onClimbable()) {
         Vec3 forward = horizontal(first.source().subtract(player.position())).normalize();
         Vec3 left = new Vec3(forward.z, 0.0, -forward.x);
         for (Action action : MOVEMENTS) {
            Vec3 direction = switch (action) {
               case LEFT -> left;
               case RIGHT -> left.reverse();
               case BACK -> forward.reverse();
               default -> throw new IllegalStateException("Expected a movement action");
            };
            if (direction.lengthSqr() == 0.0) {
               continue;
            }

            List<Vec3> offsets = predictMovement(mod.getWorld(), player, direction);
            if (offsets == null) {
               continue;
            }

            Branch moving = branch(new Decision(action, first.source(), null), predictHits(projectiles, mobThreats, bounds, offsets));
            if (moving.betterThan(best, previousAction)) {
               best = moving;
            }
         }
      }

      return best.decision().action() == Action.STAY ? null : best.decision();
   }

   private static Branch branch(Decision decision, List<Impact> hits) {
      return new Branch(decision, hits.size(), hits.isEmpty() ? Double.POSITIVE_INFINITY : hits.getFirst().ticks());
   }

   private static List<Impact> predictHits(List<Trajectory> projectiles, List<MobThreat> mobs, AABB bounds, List<Vec3> offsets) {
      List<Impact> hits = new ArrayList<>(ProjectilePrediction.impacts(projectiles, bounds, offsets));
      for (MobThreat threat : mobs) {
         Vec3 feet = new Vec3(bounds.getCenter().x, bounds.minY, bounds.getCenter().z);
         for (int tick = threat.firstTick(); tick <= threat.lastTick(); tick++) {
            Vec3 source = threat.position().add(threat.velocity().scale(tick));
            if (source.distanceToSqr(feet.add(offsets.get(tick))) < threat.reach() * threat.reach()) {
               hits.add(new Impact(source, tick, threat.blockable()));
               break;
            }
         }
      }

      hits.sort(Comparator.comparingDouble(Impact::ticks));
      return hits;
   }

   private static List<Vec3> predictMovement(ClientLevel world, LocalPlayer player, Vec3 direction) {
      List<Vec3> offsets = new ArrayList<>(HORIZON + 1);
      Vec3 offset = Vec3.ZERO;
      Vec3 velocity = horizontal(player.getDeltaMovement());
      AABB bounds = player.getBoundingBox().deflate(1.0E-5);
      double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.98 / (player.isSprinting() ? 1.3 : 1.0);
      if (player.isMovingSlowly()) {
         speed *= player.getAttributeValue(Attributes.SNEAKING_SPEED);
      }
      if (player.isUsingItem()) {
         speed *= player.getUseItem().getOrDefault(DataComponents.USE_EFFECTS, UseEffects.DEFAULT).speedMultiplier();
      }

      boolean steering = direction.lengthSqr() > 0.0;
      offsets.add(offset);
      for (int tick = 0; tick < HORIZON; tick++) {
         BlockPos floor = BlockPos.containing(player.position().add(offset).add(0.0, -0.05, 0.0));
         double friction = world.getBlockState(floor).getBlock().getFriction();
         velocity = velocity.add(direction.scale(speed * 0.216 / (friction * friction * friction)));
         Vec3 step = offset.add(velocity);
         if (velocity.lengthSqr() > 1.0E-6) {
            AABB swept = bounds.move(offset).expandTowards(velocity);
            if (!world.noCollision(player, swept) || steering && !safeStep(world, player, swept, bounds.move(step))) {
               if (steering) {
                  return null;
               }

               step = offset;
               velocity = Vec3.ZERO;
            }
         }

         offset = step;
         offsets.add(offset);
         velocity = velocity.scale(0.91 * friction);
      }

      return offsets;
   }

   private static boolean safeStep(ClientLevel world, LocalPlayer player, AABB swept, AABB end) {
      if (!world.getWorldBorder().isWithinBounds(swept)
         || !world.hasChunksAt(Mth.floor(swept.minX), Mth.floor(swept.minZ), Mth.floor(swept.maxX), Mth.floor(swept.maxZ))) {
         return false;
      }

      AABB support = new AABB(end.minX + 0.15, end.minY - 0.2, end.minZ + 0.15, end.maxX - 0.15, end.minY, end.maxZ - 0.15);
      if (!world.getBlockCollisions(player, support).iterator().hasNext()) {
         return false;
      }

      for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(swept.minX, swept.minY - 0.05, swept.minZ),
         BlockPos.containing(swept.maxX, swept.maxY, swept.maxZ))) {
         Block block = world.getBlockState(pos).getBlock();
         if (!world.getFluidState(pos).isEmpty() || block instanceof BaseFireBlock || block == Blocks.CACTUS || block == Blocks.MAGMA_BLOCK
            || block == Blocks.POWDER_SNOW || block == Blocks.SWEET_BERRY_BUSH || block == Blocks.WITHER_ROSE
            || block == Blocks.CAMPFIRE || block == Blocks.SOUL_CAMPFIRE) {
            return false;
         }
      }

      return true;
   }

   private static Shield findShield(AltoClef mod) {
      LocalPlayer player = mod.getPlayer();
      if (player.isUsingItem()) {
         ItemStack inUse = player.getUseItem();
         return inUse.is(Items.SHIELD) ? shield(player, inUse, null, player.getTicksUsingItem()) : null;
      }

      Shield held = shield(player, player.getOffhandItem(), null, 0);
      if (held == null) {
         held = shield(player, player.getMainHandItem(), null, 0);
      }
      if (held != null || !(player.containerMenu instanceof InventoryMenu) || !player.containerMenu.getCarried().isEmpty()) {
         return held;
      }

      for (Slot slot : mod.getItemStorage().getSlotsWithItemPlayerInventory(false, Items.SHIELD)) {
         if (slot instanceof PlayerSlot) {
            int equipDelay = Math.max(1, (int)Math.ceil(mod.getModSettings().getContainerItemMoveDelay() * 20.0));
            Shield spare = shield(player, StorageHelper.getItemStackInSlot(slot), slot, 0, equipDelay);
            if (spare != null) {
               return spare;
            }
         }
      }

      return null;
   }

   private static Shield shield(LocalPlayer player, ItemStack stack, Slot slot, int usedTicks) {
      return shield(player, stack, slot, usedTicks, 0);
   }

   private static Shield shield(LocalPlayer player, ItemStack stack, Slot slot, int usedTicks, int equipDelay) {
      BlocksAttacks blocking = stack.get(DataComponents.BLOCKS_ATTACKS);
      if (!stack.is(Items.SHIELD) || blocking == null || player.getCooldowns().isOnCooldown(stack)) {
         return null;
      }

      int remainingDelay = Math.max(0, blocking.blockDelayTicks() - usedTicks);
      return new Shield(slot, remainingDelay + (usedTicks > 0 ? 0 : 1) + equipDelay);
   }

   private static Vec3 horizontal(Vec3 vector) {
      return new Vec3(vector.x, 0.0, vector.z);
   }

   public enum Action {
      STAY, SHIELD, LEFT, RIGHT, BACK
   }

   public record Decision(Action action, Vec3 source, Slot shieldSlot) {}

   private record MobThreat(Vec3 position, Vec3 velocity, int firstTick, int lastTick, double reach, boolean blockable) {}

   private record Shield(Slot slot, int readyInTicks) {}

   private record Branch(Decision decision, int hits, double firstHit) {
      private boolean betterThan(Branch other, Action previousAction) {
         if (this.hits != other.hits) {
            return this.hits < other.hits;
         }
         if (this.firstHit > other.firstHit + 0.5) {
            return true;
         }

         return (other.decision.action() != Action.STAY || previousAction == Action.SHIELD) && this.firstHit == other.firstHit
            && this.decision.action() == previousAction && other.decision.action() != previousAction;
      }
   }
}
