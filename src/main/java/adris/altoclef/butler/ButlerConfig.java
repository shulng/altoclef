package adris.altoclef.butler;

import adris.altoclef.util.helpers.ConfigHelper;

public class ButlerConfig {
   private static ButlerConfig _instance = new ButlerConfig();
   public boolean useButlerBlacklist = true;
   public boolean useButlerWhitelist = false;
   public String[] whisperFormats = new String[]{"{from} {to} {message}"};
   public boolean whisperFormatDebug = true;
   public boolean sendAuthorizationResponse = true;
   public String failedAuthorizationResposne = "Sorry {from} but you are not authorized!";
   public boolean requirePrefixMsg = false;

   public static ButlerConfig getInstance() {
      return _instance;
   }

   static {
      ConfigHelper.loadConfig("configs/butler.json", ButlerConfig::new, ButlerConfig.class, newConfig -> _instance = newConfig);
   }
}
