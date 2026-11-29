package adris.altoclef.tasks.entity;

import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;

public class KillEntitiesTask extends DoToClosestEntityTask {
   public KillEntitiesTask(Predicate<Entity> shouldKill, Class<?>... entities) {
      super(KillEntityTask::new, shouldKill, entities);
   }

   public KillEntitiesTask(Class<?>... entities) {
      super(KillEntityTask::new, entities);
   }
}
