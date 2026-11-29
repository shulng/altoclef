package adris.altoclef.commandsystem;

import adris.altoclef.commandsystem.exception.CommandException;
import adris.altoclef.commandsystem.exception.CommandNotFinishedException;
import java.util.ArrayList;
import java.util.List;

public class StringReader {
   private final List<String> parts;
   private final List<Integer> indexStarts;

   public StringReader(String line) {
      this.parts = new ArrayList<>();
      this.indexStarts = new ArrayList<>();
      String[] tokens = line.split(" ", -1);
      int from = 0;

      for (String tok : tokens) {
         int start = line.indexOf(tok, from);
         this.parts.add(tok);
         this.indexStarts.add(start);
         from = start + tok.length() + 1;
      }

      this.indexStarts.add(line.length());
   }

   private StringReader(List<String> parts, List<Integer> indexStarts) {
      this.parts = parts;
      this.indexStarts = indexStarts;
   }

   public String next() throws CommandException {
      if (this.parts.isEmpty()) {
         throw new CommandNotFinishedException("String was fully consumed!");
      }

      this.indexStarts.removeFirst();
      return this.parts.removeFirst();
   }

   public String nextOrEmpty() {
      if (this.parts.isEmpty()) {
         return "";
      }

      try {
         return this.next();
      } catch (CommandException e) {
         throw new IllegalStateException();
      }
   }

   public int size() {
      return this.parts.size();
   }

   public String peek() throws CommandException {
      if (this.parts.isEmpty()) {
         throw new CommandNotFinishedException("String was fully consumed!");
      } else {
         return this.parts.getFirst();
      }
   }

   public Character nextChar() throws CommandException {
      if (this.parts.isEmpty()) {
         throw new CommandNotFinishedException("String was fully consumed!");
      } else {
         String part = this.parts.getFirst();
         if (part.length() == 1) {
            this.indexStarts.removeFirst();
            return this.parts.removeFirst().charAt(0);
         } else {
            this.parts.set(0, part.substring(1));
            return part.charAt(0);
         }
      }
   }

   public boolean hasNext() {
      return !this.parts.isEmpty();
   }

   public int getIndex() {
      return this.indexStarts.getFirst();
   }

   public StringReader copy() {
      return new StringReader(new ArrayList<>(this.parts), new ArrayList<>(this.indexStarts));
   }

   public void set(StringReader other) {
      this.parts.clear();
      this.parts.addAll(other.parts);
      this.indexStarts.clear();
      this.indexStarts.addAll(other.indexStarts);
   }
}
