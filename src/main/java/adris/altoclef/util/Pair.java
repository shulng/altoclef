package adris.altoclef.util;

import java.util.Objects;

public class Pair<L, R> {
   private L left;
   private R right;

   public Pair(L left, R right) {
      this.left = left;
      this.right = right;
   }

   public L getLeft() {
      return this.left;
   }

   public R getRight() {
      return this.right;
   }

   public void setLeft(L value) {
      this.left = value;
   }

   public void setRight(R value) {
      this.right = value;
   }

   @Override
   public String toString() {
      return "Pair{left=" + this.left + ", right=" + this.right + "}";
   }

   @Override
   public boolean equals(Object o) {
      return !(o instanceof Pair<?, ?> pair) ? false : Objects.equals(this.left, pair.left) && Objects.equals(this.right, pair.right);
   }

   @Override
   public int hashCode() {
      return Objects.hash(this.left, this.right);
   }
}
