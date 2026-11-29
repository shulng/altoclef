package adris.altoclef.eventbus.events;

public class SendChatEvent {
   public String message;
   private boolean cancelled;

   public SendChatEvent(String message) {
      this.message = message;
   }

   public void cancel() {
      this.cancelled = true;
   }

   public boolean isCancelled() {
      return this.cancelled;
   }
}
