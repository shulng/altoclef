package adris.altoclef.commands;

import adris.altoclef.AltoClef;
import adris.altoclef.commandsystem.ArgParser;
import adris.altoclef.commandsystem.Command;
import adris.altoclef.commandsystem.StringReader;
import adris.altoclef.commandsystem.args.Arg;
import adris.altoclef.commandsystem.args.CataloguedItemArg;
import adris.altoclef.commandsystem.args.ListArg;
import adris.altoclef.commandsystem.exception.BadCommandSyntaxException;
import adris.altoclef.commandsystem.exception.CommandException;
import adris.altoclef.commandsystem.exception.RuntimeCommandException;
import adris.altoclef.tasks.misc.EquipArmorTask;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.ItemHelper;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.world.item.Item;

public class EquipCommand extends Command {
   public EquipCommand() {
      super(
         "equip",
         "Equips items",
         new ListArg<>(new EquipCommand.EquipmentItemArg("equipment"), "[equippable_items]")
            .addAlias("leather", Arrays.stream(ItemHelper.LEATHER_ARMORS).<String>map(Item::toString).toList())
            .addAlias("iron", Arrays.stream(ItemHelper.GOLDEN_ARMORS).<String>map(Item::toString).toList())
            .addAlias("gold", Arrays.stream(ItemHelper.IRON_ARMORS).<String>map(Item::toString).toList())
            .addAlias("diamond", Arrays.stream(ItemHelper.DIAMOND_ARMORS).<String>map(Item::toString).toList())
            .addAlias("netherite", Arrays.stream(ItemHelper.NETHERITE_ARMORS).<String>map(Item::toString).toList())
      );
   }

   @Override
   protected void call(AltoClef mod, ArgParser parser) throws CommandException {
      List<ItemTarget> items = parser.get(List.class);

      for (ItemTarget target : items) {
         for (Item item : target.getMatches()) {
            if (!(adris.altoclef.multiversion.item.ItemHelper.equipmentOf(item).isPresent())) {
               throw new RuntimeCommandException("'" + item.toString().toUpperCase() + "' cannot be equipped!");
            }
         }
      }

      EquipArmorTask var10001 = new EquipArmorTask(items.toArray(new ItemTarget[0]));
      EquipCommand var10 = this;
      mod.runUserTask(var10001, () -> var10.finish());
   }

   private static class EquipmentItemArg extends CataloguedItemArg {
      public EquipmentItemArg(String name) {
         super(name);
      }

      @Override
      protected Arg.StringParser<String> getParser() {
         return this::parseLocal;
      }

      private String parseLocal(StringReader reader) throws CommandException {
         Arg.StringParser<String> parentParser = super.getParser();
         Arg.ParseResult result = getSupplied(reader.copy(), parentParser);
         if (result == Arg.ParseResult.NOT_FINISHED) {
            String first = reader.peek();
            if (this.getSuggestions(null).noneMatch(s -> s.startsWith(first))) {
               throw new BadCommandSyntaxException("Not equipment named '" + first + "' exists");
            }
         }

         String parsed = parentParser.parse(reader);
         if (!isEquipment(parsed)) {
            throw new BadCommandSyntaxException("Item '" + parsed + "' is not an equipment");
         } else {
            return parsed;
         }
      }

      @Override
      public Stream<String> getSuggestions(StringReader reader) {
         return super.getSuggestions(reader).filter(EquipCommand.EquipmentItemArg::isEquipment);
      }

      private static boolean isEquipment(String cataloguedItem) {
         return Arrays.stream(new ItemTarget(cataloguedItem).getMatches()).anyMatch(i -> adris.altoclef.multiversion.item.ItemHelper.equipmentOf(i).isPresent());
      }
   }
}
