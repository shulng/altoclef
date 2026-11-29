package adris.altoclef.commandsystem.args;

import adris.altoclef.commandsystem.GotoTarget;
import adris.altoclef.commandsystem.StringReader;
import adris.altoclef.commandsystem.exception.BadCommandSyntaxException;
import adris.altoclef.commandsystem.exception.CommandException;
import adris.altoclef.commandsystem.exception.CommandNotFinishedException;
import adris.altoclef.util.Dimension;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;

public class GoToTargetArg extends Arg<GotoTarget> {
   public GoToTargetArg(String name) {
      super(name);
   }

   public GoToTargetArg(String name, GotoTarget defaultValue, boolean showDefault) {
      super(name, defaultValue, showDefault);
   }

   public static GotoTarget parse(StringReader reader) throws CommandException {
      List<Integer> numbers = new ArrayList<>();

      Integer num;
      while (numbers.size() < 3 && (num = Arg.parseIfSupplied(reader, IntArg::parse)) != null) {
         numbers.add(num);
      }

      Dimension dimension = Arg.parseIfSupplied(reader, r -> EnumArg.parse(r, Dimension.class));
      if (numbers.isEmpty() && dimension == null) {
         throw new CommandNotFinishedException("Expected coordinates and/or dimension");
      }

      int x = 0;
      int y = 0;
      int z = 0;

      return new GotoTarget(x, y, z, dimension, switch (numbers.size()) {
         case 0 -> GotoTarget.GotoTargetCoordType.NONE;
         case 1 -> {
            y = numbers.getFirst();
            yield GotoTarget.GotoTargetCoordType.Y;
         }
         case 2 -> {
            x = numbers.get(0);
            z = numbers.get(1);
            yield GotoTarget.GotoTargetCoordType.XZ;
         }
         case 3 -> {
            x = numbers.get(0);
            y = numbers.get(1);
            z = numbers.get(2);
            yield GotoTarget.GotoTargetCoordType.XYZ;
         }
         default -> throw new BadCommandSyntaxException("Unexpected number of integers passed to coordinate: " + numbers.size());
      });
   }

   private static List<String> getCoordsSuggestion(Minecraft client, List<Integer> numbers) {
      BlockPos pos;
      if (client.hitResult instanceof BlockHitResult blockHit) {
         pos = blockHit.getBlockPos();
      } else {
         pos = client.player.blockPosition();
      }

      return numbers.isEmpty() ? List.of(pos.getX() + " " + pos.getY() + " " + pos.getZ(), pos.getX() + " " + pos.getZ(), pos.getY() + "") : List.of();
   }

   @Override
   public Class<GotoTarget> getType() {
      return GotoTarget.class;
   }

   @Override
   protected Arg.StringParser<GotoTarget> getParser() {
      return GoToTargetArg::parse;
   }

   @Override
   public Stream<String> getSuggestions(StringReader reader) {
      List<Integer> numbers = new ArrayList<>();

      Integer num;
      while (numbers.size() < 3 && (num = Arg.parseIfSupplied(reader, IntArg::parse)) != null) {
         numbers.add(num);
      }

      if (numbers.isEmpty()) {
         Minecraft client = Minecraft.getInstance();
         if (client != null && client.player != null) {
            List<String> suggestion = getCoordsSuggestion(client, numbers);
            return Stream.concat(suggestion.stream(), EnumArg.suggestions(Dimension.class));
         } else {
            return Stream.empty();
         }
      } else {
         return EnumArg.suggestions(Dimension.class);
      }
   }

   @Override
   public String getTypeName() {
      return "GoTo Target";
   }
}
