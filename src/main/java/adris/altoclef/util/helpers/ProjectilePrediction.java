package adris.altoclef.util.helpers;

import adris.altoclef.AltoClef;
import adris.altoclef.util.baritone.CachedProjectile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.hurtingprojectile.DragonFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.BreezeWindCharge;
import net.minecraft.world.entity.projectile.throwableitemprojectile.AbstractThrownPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownLingeringPotion;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class ProjectilePrediction {
   public static final int HORIZON_TICKS = 12;
   private static final double TRACKING_RANGE_SQUARED = 32.0 * 32.0;
   private static final double MAX_STEP_DISTANCE_SQUARED = 16.0 * 16.0;

   private ProjectilePrediction() {}

   public static List<Trajectory> capture(AltoClef mod) {
      ClientLevel world = mod.getWorld();
      LocalPlayer player = mod.getPlayer();
      if (world == null || player == null) {
         return List.of();
      }

      Vec3 playerPosition = player.position();
      List<CachedProjectile> candidates = mod.getEntityTracker().getProjectiles().stream()
         .filter(shot -> shot.position.distanceToSqr(playerPosition) <= TRACKING_RANGE_SQUARED && isThreat(shot.entity, world))
         .sorted(Comparator.comparingDouble(shot -> shot.position.distanceToSqr(playerPosition)))
         .toList();
      List<Trajectory> trajectories = new ArrayList<>(candidates.size());
      for (CachedProjectile shot : candidates) {
         Trajectory trajectory = capture(world, shot);
         if (!trajectory.segments().isEmpty()) {
            trajectories.add(trajectory);
         }
      }

      return List.copyOf(trajectories);
   }

   private static boolean isThreat(Projectile projectile, ClientLevel world) {
      if (projectile == null || !projectile.isAlive() || projectile.level() != world || projectile.getOwner() instanceof Player) {
         return false;
      }

      if (projectile instanceof AbstractArrow arrow) {
         return !arrow.isNoPhysics();
      }

      if (projectile instanceof AbstractThrownPotion potion) {
         PotionContents contents = potion.getItem().getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
         for (MobEffectInstance effect : contents.getAllEffects()) {
            if (effect.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
               return true;
            }
         }

         return false;
      }

      return projectile instanceof SmallFireball || projectile instanceof LargeFireball || projectile instanceof DragonFireball
         || projectile instanceof WitherSkull || projectile instanceof BreezeWindCharge;
   }

   private static Trajectory capture(ClientLevel world, CachedProjectile shot) {
      Projectile projectile = shot.entity;
      Vec3 start = shot.position;
      Vec3 velocity = shot.velocity;
      double gravity = projectile.getGravity();
      List<Segment> segments = new ArrayList<>(HORIZON_TICKS);

      for (int tick = 0; tick < HORIZON_TICKS; tick++) {
         BlockPos startBlock = BlockPos.containing(start);
         boolean inWater = tick == 0 ? projectile.isInWater() : world.getFluidState(startBlock).is(FluidTags.WATER);
         if (projectile instanceof AbstractHurtingProjectile fireball) {
            velocity = velocity.add(velocity.normalize().scale(fireball.accelerationPower)).scale(fireballDrag(fireball, inWater));
         } else if (projectile instanceof AbstractThrownPotion) {
            velocity = velocity.add(0.0, -gravity, 0.0).scale(inWater ? 0.8F : 0.99F);
         }

         double speedSquared = velocity.lengthSqr();
         if (!Double.isFinite(speedSquared) || speedSquared > MAX_STEP_DISTANCE_SQUARED) {
            break;
         }

         Vec3 end = start.add(velocity);
         BlockPos endBlock = BlockPos.containing(end);
         if (!world.hasChunksAt(Math.min(startBlock.getX(), endBlock.getX()), Math.min(startBlock.getZ(), endBlock.getZ()),
            Math.max(startBlock.getX(), endBlock.getX()), Math.max(startBlock.getZ(), endBlock.getZ()))) {
            break;
         }

         BlockHitResult blockHit = world.clipIncludingBorder(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, projectile));
         boolean hitsBlock = blockHit.getType() == HitResult.Type.BLOCK;
         double duration = 1.0;
         if (hitsBlock) {
            end = blockHit.getLocation();
            duration = speedSquared == 0.0 ? 0.0 : Math.min(1.0, Math.sqrt(start.distanceToSqr(end) / speedSquared));
         }

         double margin = Math.clamp((projectile.tickCount + tick - 1) / 20.0F, 0.0F, 0.3F);
         segments.add(new Segment(start, end, tick, duration, margin, hitsBlock));
         if (hitsBlock) {
            break;
         }

         start = end;
         if (projectile instanceof AbstractArrow) {
            float drag = inWater && !(projectile instanceof ThrownTrident) ? 0.6F : 0.99F;
            velocity = velocity.scale(drag).add(0.0, -gravity, 0.0);
         }
      }

      boolean blockable = projectile instanceof AbstractArrow arrow && arrow.getPierceLevel() == 0 || projectile instanceof SmallFireball;
      return new Trajectory(shot.position, segments, blockable, splashRadius(projectile), projectile);
   }

   private static float fireballDrag(AbstractHurtingProjectile projectile, boolean inWater) {
      if (projectile instanceof BreezeWindCharge) {
         return 1.0F;
      }

      if (inWater) {
         return 0.8F;
      }

      return projectile instanceof WitherSkull skull && skull.isDangerous() ? 0.73F : 0.95F;
   }

   private static double splashRadius(Projectile projectile) {
      if (projectile instanceof ThrownSplashPotion) {
         return 4.0;
      }

      if (projectile instanceof ThrownLingeringPotion || projectile instanceof DragonFireball) {
         return 3.0;
      }

      if (projectile instanceof LargeFireball || projectile instanceof WitherSkull) {
         return 2.0;
      }

      return projectile instanceof BreezeWindCharge ? 6.0 : 0.0;
   }

   public static List<Impact> impacts(List<Trajectory> trajectories, AABB playerBounds, List<Vec3> playerOffsets) {
      List<Impact> impacts = new ArrayList<>(trajectories.size());
      for (Trajectory trajectory : trajectories) {
         for (Segment segment : trajectory.segments()) {
            int tick = segment.tick();
            Vec3 previousOffset = playerOffsets.get(Math.max(0, tick - 1));
            Vec3 currentOffset = playerOffsets.get(tick);
            AABB possibleBounds = playerBounds.move(previousOffset).expandTowards(currentOffset.subtract(previousOffset));
            AABB hitBounds = possibleBounds.inflate(segment.margin());
            double time;
            if (!(trajectory.projectile() instanceof AbstractArrow) && hitBounds.contains(segment.start())) {
               time = tick;
            } else {
               Optional<Vec3> hit = trajectory.projectile() instanceof AbstractArrow arrow && !(arrow instanceof ThrownTrident)
                  ? clipArrow(arrow, segment, possibleBounds, hitBounds)
                  : hitBounds.clip(segment.start(), segment.end());
               if (hit.isPresent()) {
                  double fraction = Math.sqrt(segment.start().distanceToSqr(hit.get()) / segment.start().distanceToSqr(segment.end()));
                  time = tick + fraction * segment.duration();
               } else if (segment.hitsBlock() && trajectory.splashRadius() > 0.0
                  && isInSplashRange(possibleBounds, segment.end(), trajectory.splashRadius())) {
                  time = tick + segment.duration();
               } else {
                  continue;
               }
            }

            impacts.add(new Impact(trajectory.source(), time, trajectory.blockable()));
            break;
         }
      }

      return List.copyOf(impacts);
   }

   private static Optional<Vec3> clipArrow(AbstractArrow arrow, Segment segment, AABB bounds, AABB paddedBounds) {
      Optional<Vec3> direct = bounds.clip(segment.start(), segment.end());
      if (direct.isPresent() || segment.margin() == 0.0) {
         return direct;
      }

      return paddedBounds.clip(segment.start(), segment.end()).filter(entry -> {
         BlockHitResult obstruction = arrow.level().clipIncludingBorder(
            new ClipContext(entry, bounds.getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, arrow)
         );
         return bounds.clip(entry, obstruction.getLocation()).isPresent();
      });
   }

   private static boolean isInSplashRange(AABB bounds, Vec3 impact, double radius) {
      return bounds.distanceToSqr(impact) < radius * radius
         && (radius != 4.0 || impact.y >= bounds.minY - 2.0 && impact.y <= bounds.maxY + 2.0);
   }

   public record Impact(Vec3 source, double ticks, boolean blockable) {}

   public record Trajectory(Vec3 source, List<Segment> segments, boolean blockable, double splashRadius, Projectile projectile) {
      public Trajectory {
         segments = List.copyOf(segments);
      }
   }

   public record Segment(Vec3 start, Vec3 end, int tick, double duration, double margin, boolean hitsBlock) {}
}
