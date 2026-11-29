package adris.altoclef.commands;

import adris.altoclef.AltoClef;
import adris.altoclef.commandsystem.ArgParser;
import adris.altoclef.commandsystem.Command;
import adris.altoclef.commandsystem.GotoTarget;
import adris.altoclef.commandsystem.args.GoToTargetArg;
import adris.altoclef.commandsystem.args.ItemTargetArg;
import adris.altoclef.commandsystem.args.ListArg;
import adris.altoclef.commandsystem.args.StringArg;
import adris.altoclef.commandsystem.exception.CommandException;
import adris.altoclef.tasks.entity.GiveItemToPlayerTask;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.ItemHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;

public class GiveCommand extends Command {
   public GiveCommand() {
      super(
         "give",
         "Collect an item and give it to you or someone else",
         new StringArg("username"),
         new ListArg<>(new ItemTargetArg("items"), "items"),
         new GoToTargetArg("cordinates", null, false)
      );
   }

   @Override
   protected void call(AltoClef mod, ArgParser parser) throws CommandException {
      mod.logWarning("This command is deprecated!");
      String username = parser.get(String.class);
      if (username == null) {
         if (!mod.getButler().hasCurrentUser()) {
            mod.logWarning("No butler user currently present. Running this command with no user argument can ONLY be done via butler.");
            this.finish();
            return;
         }

         username = mod.getButler().getCurrentUser();
      }

      List<ItemTarget> requested = parser.get(List.class);
      if (requested != null && !requested.isEmpty()) {
         List<ItemTarget> resolved = new ArrayList<>();

         for (ItemTarget req : requested) {
            ItemTarget best = req;

            for (int i = 0; i < mod.getPlayer().getInventory().getContainerSize(); i++) {
               ItemStack stack = mod.getPlayer().getInventory().getItem(i);
               if (!stack.isEmpty()) {
                  String invName = ItemHelper.stripItemName(stack.getItem());
                  if (invName.equalsIgnoreCase(req.getCatalogueName())) {
                     best = new ItemTarget(stack.getItem(), req.getTargetCount());
                     break;
                  }
               }
            }

            resolved.add(best);
         }

         GotoTarget cordinates = parser.get(GotoTarget.class);

         for (ItemTarget target : resolved) {
            if (cordinates == null) {
               mod.log(String.format("USER: %s : ITEM: %s x %d.", username, target.getCatalogueName(), target.getTargetCount()));
               GiveItemToPlayerTask var10001 = new GiveItemToPlayerTask(username, target);
               GiveCommand var15 = this;
               mod.runUserTask(var10001, () -> var15.finish());
            } else {
               mod.log(
                  String.format(
                     "USER: %s : ITEM: %s x %d. Final Location: %d, %d, %d",
                     username,
                     target.getCatalogueName(),
                     target.getTargetCount(),
                     cordinates.getX(),
                     cordinates.getY(),
                     cordinates.getZ()
                  )
               );
               GiveItemToPlayerTask var17 = new GiveItemToPlayerTask(username, cordinates, target);
               GiveCommand var16 = this;
               mod.runUserTask(var17, () -> var16.finish());
            }
         }
      } else {
         mod.logWarning("No items specified to give.");
         this.finish();
      }
   }
}
