package adris.altoclef.util.helpers;

import adris.altoclef.Debug;
import adris.altoclef.util.serialization.BlockPosDeserializer;
import adris.altoclef.util.serialization.BlockPosSerializer;
import adris.altoclef.util.serialization.ChunkPosDeserializer;
import adris.altoclef.util.serialization.ChunkPosSerializer;
import adris.altoclef.util.serialization.IFailableConfigFile;
import adris.altoclef.util.serialization.IListConfigFile;
import adris.altoclef.util.serialization.Vec3dDeserializer;
import adris.altoclef.util.serialization.Vec3dSerializer;
import com.fasterxml.jackson.core.util.DefaultIndenter;
import com.fasterxml.jackson.core.util.DefaultPrettyPrinter;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.module.SimpleModule;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Scanner;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;

public class ConfigHelper {
   private static final String ALTO_FOLDER = "altoclef";
   private static final HashMap<String, Runnable> loadedConfigs = new HashMap<>();

   private static File getConfigFile(String path) {
      return Paths.get("altoclef", path).toFile();
   }

   public static void reloadAllConfigs() {
      for (Runnable reload : loadedConfigs.values()) {
         reload.run();
      }
   }

   private static <T> T getConfig(String path, Supplier<T> getDefault, Class<T> classToLoad) {
      T result = getDefault.get();
      File loadFrom = getConfigFile(path);
      if (!loadFrom.exists()) {
         saveConfig(path, result);
         return result;
      }

      ObjectMapper mapper = new ObjectMapper();
      SimpleModule module = new SimpleModule();
      module.addDeserializer(Vec3.class, new Vec3dDeserializer());
      module.addDeserializer(ChunkPos.class, new ChunkPosDeserializer());
      module.addDeserializer(BlockPos.class, new BlockPosDeserializer());
      mapper.registerModule(module);
      boolean failed = false;

      try {
         result = (T)mapper.readValue(loadFrom, classToLoad);
      } catch (JsonMappingException ex) {
         Debug.logError(
            "Failed to parse Config file of type "
               + classToLoad.getSimpleName()
               + "at "
               + path
               + ". JSON Error Message: "
               + ex.getMessage()
               + ".\n JSON Error STACK TRACE:\n\n",
            ex
         );
         if (result instanceof IFailableConfigFile failable) {
            failable.failedToLoad();
         }

         failed = true;
      } catch (IOException e) {
         Debug.logError("Failed to read Config at " + path + ".", e);
         if (result instanceof IFailableConfigFile failable) {
            failable.failedToLoad();
         }

         failed = true;
      }

      if (!failed) {
         saveConfig(path, result);
      }

      return result;
   }

   public static <T> void loadConfig(String path, Supplier<T> getDefault, Class<T> classToLoad, Consumer<T> onReload) {
      T result = getConfig(path, getDefault, classToLoad);
      loadedConfigs.put(path, () -> onReload.accept(getConfig(path, getDefault, classToLoad)));
      onReload.accept(result);
   }

   public static <T> void saveConfig(String path, T config) {
      ObjectMapper mapper = new ObjectMapper();
      SimpleModule module = new SimpleModule();
      module.addSerializer(Vec3.class, new Vec3dSerializer());
      module.addSerializer(BlockPos.class, new BlockPosSerializer());
      module.addSerializer(ChunkPos.class, new ChunkPosSerializer());
      mapper.registerModule(module);
      File toSave = getConfigFile(path);
      if (!toSave.getParentFile().exists()) {
         toSave.getParentFile().mkdirs();
      }

      try {
         mapper.enable(SerializationFeature.INDENT_OUTPUT);
         DefaultPrettyPrinter prettyPrinter = new DefaultPrettyPrinter();
         prettyPrinter.indentArraysWith(DefaultIndenter.SYSTEM_LINEFEED_INSTANCE);
         mapper.writer(prettyPrinter).writeValue(toSave, config);
      } catch (IOException e) {
         Debug.logError("Failed to save config!", e);
      }
   }

   private static <T extends IListConfigFile> T getListConfig(String path, Supplier<T> getDefault) {
      T result = (T)getDefault.get();
      result.onLoadStart();
      File loadFrom = getConfigFile(path);
      if (!loadFrom.exists()) {
         Debug.logInternal("Lists file not found at " + path);
         return result;
      }

      try {
         FileInputStream fis = new FileInputStream(loadFrom);
         Scanner sc = new Scanner(fis);

         while (sc.hasNextLine()) {
            String line = trimComment(sc.nextLine()).trim();
            if (!line.isEmpty()) {
               result.addLine(line);
            }
         }

         sc.close();
         return result;
      } catch (IOException e) {
         Debug.logError("Failed to load list config file (" + loadFrom + ")", e);
         return null;
      }
   }

   public static <T extends IListConfigFile> void loadListConfig(String path, Supplier<T> getDefault, Consumer<T> onReload) {
      T result = getListConfig(path, getDefault);
      loadedConfigs.put(path, () -> onReload.accept(getListConfig(path, getDefault)));
      onReload.accept(result);
   }

   private static String trimComment(String line) {
      int pound = line.indexOf(35);
      return pound == -1 ? line : line.substring(0, pound);
   }

   public static void ensureCommentedListFileExists(String path, String startingComment) {
      File loadFrom = getConfigFile(path);
      if (!loadFrom.exists()) {
         StringBuilder result = new StringBuilder();

         for (String line : startingComment.split("\\r?\\n")) {
            if (!line.isEmpty()) {
               result.append("# ").append(line).append("\n");
            }
         }

         try {
            Files.write(loadFrom.toPath(), result.toString().getBytes());
         } catch (IOException e) {
            Debug.logError("Failed to write list config to (" + loadFrom + ")", e);
         }
      }
   }
}
