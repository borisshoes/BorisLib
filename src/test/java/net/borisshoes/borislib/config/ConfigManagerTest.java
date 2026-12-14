package net.borisshoes.borislib.config;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.serialization.Lifecycle;
import net.borisshoes.borislib.config.values.*;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.StringRepresentable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class ConfigManagerTest {
   private static final String MOD_ID = "borislib_test";
   private static int registryCount = 0;

   private enum Mode implements StringRepresentable {
      FIRST_MODE("first"),
      SECOND_MODE("second"),
      THIRD("third");

      private final String serializedName;

      Mode(String serializedName){
         this.serializedName = serializedName;
      }

      @Override
      public String getSerializedName(){
         return serializedName;
      }
   }

   @TempDir
   Path tempDir;
   private Path file;

   private IntConfigValue power;
   private DoubleConfigValue speed;
   private FloatConfigValue volume;
   private BooleanConfigValue enabled;
   private StringConfigValue greeting;
   private EnumConfigValue<Mode> mode;
   private ListConfigValue<Integer, IntConfigValue> ids;
   private IConfigSetting<?> powerSetting;
   private IConfigSetting<?> speedSetting;
   private IConfigSetting<?> volumeSetting;
   private IConfigSetting<?> enabledSetting;
   private IConfigSetting<?> greetingSetting;
   private IConfigSetting<?> modeSetting;
   private IConfigSetting<?> idsSetting;

   @BeforeAll
   static void bootstrap(){
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @BeforeEach
   void setUp(){
      file = tempDir.resolve("test.properties");
      newValues();
   }

   /** Replaces every config value with a fresh instance, as a restarted game would have. */
   private void newValues(){
      power = new IntConfigValue("maxPower", 5, new IntConfigValue.IntLimits(0, 10));
      speed = new DoubleConfigValue("speedFactor", 1.5, new DoubleConfigValue.DoubleLimits(0.0, 4.0));
      volume = new FloatConfigValue("volume", 0.5f, new FloatConfigValue.FloatLimits(0.0f, 1.0f));
      enabled = new BooleanConfigValue("enabled", true);
      greeting = new StringConfigValue("greeting", "hello");
      mode = new EnumConfigValue<>("mode", Mode.FIRST_MODE, Mode.class);
      ids = new ListConfigValue<>("ids", List.of(1, 2), new IntConfigValue("id", 0));
      powerSetting = new ConfigSetting<>(power);
      speedSetting = new ConfigSetting<>(speed);
      volumeSetting = new ConfigSetting<>(volume);
      enabledSetting = new ConfigSetting<>(enabled);
      greetingSetting = new ConfigSetting<>(greeting);
      modeSetting = new ConfigSetting<>(mode);
      idsSetting = new ConfigSetting<>(ids);
   }

   private static Registry<IConfigSetting<?>> registry(IConfigSetting<?>... settings){
      Registry<IConfigSetting<?>> registry = new MappedRegistry<>(ResourceKey.createRegistryKey(Identifier.fromNamespaceAndPath(MOD_ID, "config_" + registryCount++)), Lifecycle.stable());
      for(IConfigSetting<?> setting : settings){
         Registry.register(registry, Identifier.fromNamespaceAndPath(MOD_ID, setting.getId()), setting);
      }
      return registry;
   }

   private ConfigManager manager(){
      // An absolute file name resolves to itself, so the file lands in the temp dir instead of the config dir
      return new ConfigManager(MOD_ID, "BorisLib Test", file.toAbsolutePath().toString(), registry(powerSetting, speedSetting, volumeSetting, enabledSetting, greetingSetting, modeSetting, idsSetting));
   }

   private void writeFile(String... lines) throws IOException{
      Files.write(file, List.of(lines));
   }

   private List<String> readFile() throws IOException{
      return Files.readAllLines(file);
   }

   private static Set<String> childNames(CommandNode<CommandSourceStack> node){
      return node.getChildren().stream().map(CommandNode::getName).collect(Collectors.toSet());
   }

   @Test
   void missingFileIsCreatedWithDefaults() throws IOException{
      ConfigManager config = manager();
      assertTrue(Files.exists(file));
      assertFalse(Files.exists(tempDir.resolve("test.properties.tmp")));
      List<String> lines = readFile();
      assertTrue(lines.getFirst().startsWith("# BorisLib Test Configuration File | "));
      assertTrue(lines.contains("maxPower = 5"));
      assertTrue(lines.contains("speedFactor = 1.5"));
      assertTrue(lines.contains("volume = 0.5"));
      assertTrue(lines.contains("enabled = true"));
      assertTrue(lines.contains("greeting = hello"));
      assertTrue(lines.contains("mode = first"));
      assertTrue(lines.contains("ids = 1, 2"));
      assertEquals(5, config.getInt(powerSetting));
      assertTrue(config.getBoolean(enabledSetting));
   }

   @Test
   void settingsAreWrittenInRegistrationOrder() throws IOException{
      manager();
      List<String> settingLines = readFile().stream().filter(line -> !line.startsWith("#") && line.contains("=")).map(line -> line.substring(0, line.indexOf(' '))).toList();
      assertEquals(List.of("maxPower", "speedFactor", "volume", "enabled", "greeting", "mode", "ids"), settingLines);
   }

   @Test
   void readsValuesFromFile() throws IOException{
      writeFile(
            "# a comment = with an equals sign",
            "! another comment style",
            "",
            "   ",
            "a line without an equals sign",
            "maxPower=7",
            "  speedFactor   =   2.25  ",
            "volume = 0.75",
            "enabled = false",
            "greeting = hi there",
            "mode = SECOND",
            "ids = [4, 5, 6]");
      ConfigManager config = manager();
      assertEquals(7, config.getInt(powerSetting));
      assertEquals(2.25, config.getDouble(speedSetting));
      assertEquals(0.75f, config.getFloat(volumeSetting));
      assertFalse(config.getBoolean(enabledSetting));
      assertEquals("hi there", config.getString(greetingSetting));
      assertEquals(Mode.SECOND_MODE, config.getValue(modeSetting));
      assertEquals(List.of(4, 5, 6), config.getIntList(idsSetting));
      // Saving rewrites the values in their canonical form
      List<String> lines = readFile();
      assertTrue(lines.contains("maxPower = 7"));
      assertTrue(lines.contains("mode = second"));
      assertTrue(lines.contains("ids = 4, 5, 6"));
   }

   @Test
   void valueIsEverythingAfterTheFirstEquals() throws IOException{
      writeFile("greeting = a=b=c");
      assertEquals("a=b=c", manager().getString(greetingSetting));
   }

   @Test
   void laterLinesWinForTheSameSetting() throws IOException{
      writeFile("maxPower = 2", "maxPower = 3");
      assertEquals(3, manager().getInt(powerSetting));
   }

   @Test
   void outOfRangeNumbersAreClampedAndSavedClamped() throws IOException{
      writeFile("maxPower = 50", "speedFactor = -1", "volume = 2");
      ConfigManager config = manager();
      assertEquals(10, config.getInt(powerSetting));
      assertEquals(0.0, config.getDouble(speedSetting));
      assertEquals(1.0f, config.getFloat(volumeSetting));
      List<String> lines = readFile();
      assertTrue(lines.contains("maxPower = 10"));
      assertTrue(lines.contains("speedFactor = 0.0"));
      assertTrue(lines.contains("volume = 1.0"));
   }

   @Test
   void invalidValueUsesDefaultAndKeepsTheUsersText() throws IOException{
      writeFile("maxPower = lots", "speedFactor = fast");
      ConfigManager config = manager();
      assertEquals(5, config.getInt(powerSetting));
      assertEquals(1.5, config.getDouble(speedSetting));
      List<String> lines = readFile();
      int index = lines.indexOf("maxPower = lots");
      assertTrue(index > 0);
      assertEquals("# Invalid value, using the default (5) until it is fixed", lines.get(index - 1));
      assertTrue(lines.contains("speedFactor = fast"));
      assertFalse(lines.contains("maxPower = 5"));

      // The kept text survives being read back by a restarted game
      newValues();
      ConfigManager reloaded = manager();
      assertEquals(5, reloaded.getInt(powerSetting));
      assertTrue(readFile().contains("maxPower = lots"));
   }

   @Test
   void fixingAnInvalidValueInTheFileClearsIt() throws IOException{
      writeFile("maxPower = lots");
      ConfigManager config = manager();
      writeFile("maxPower = 8");
      config.read();
      config.save();
      assertEquals(8, config.getInt(powerSetting));
      List<String> lines = readFile();
      assertTrue(lines.contains("maxPower = 8"));
      assertTrue(lines.stream().noneMatch(line -> line.startsWith("# Invalid value")));
   }

   @Test
   void unparseableTextThatStillParsesIsNotKept() throws IOException{
      // Pins current behaviour: booleans, enums and lists turn bad text into a value instead of failing, so the
      // original text is replaced on save
      writeFile("enabled = yes", "mode = fourth", "ids = 1, x");
      ConfigManager config = manager();
      assertFalse(config.getBoolean(enabledSetting));
      assertEquals(Mode.FIRST_MODE, config.getValue(modeSetting));
      assertEquals(List.of(1, 2), config.getIntList(idsSetting));
      List<String> lines = readFile();
      assertTrue(lines.contains("enabled = false"));
      assertTrue(lines.contains("mode = first"));
      assertTrue(lines.contains("ids = 1, 2"));
   }

   @Test
   void unknownSettingsAreKeptAcrossSaves() throws IOException{
      writeFile("maxPower = 6", "removedSetting = 3", "anotherOne = some text");
      ConfigManager config = manager();
      config.save();
      List<String> lines = readFile();
      int header = lines.indexOf("# Unrecognized settings (kept by BorisLib, not used by this version)");
      assertTrue(header > lines.indexOf("ids = 1, 2"));
      assertEquals(List.of("removedSetting = 3", "anotherOne = some text"), lines.subList(header + 1, lines.size()));

      newValues();
      manager();
      List<String> reloaded = readFile();
      assertTrue(reloaded.contains("removedSetting = 3"));
      assertTrue(reloaded.contains("anotherOne = some text"));
      assertEquals(1, reloaded.stream().filter(line -> line.startsWith("removedSetting")).count());
   }

   @Test
   void noUnknownSectionWhenEverySettingIsKnown() throws IOException{
      manager();
      assertTrue(readFile().stream().noneMatch(line -> line.startsWith("# Unrecognized settings")));
   }

   @Test
   void readResetsSettingsMissingFromTheFile() throws IOException{
      writeFile("maxPower = 9", "enabled = false");
      ConfigManager config = manager();
      assertEquals(9, config.getInt(powerSetting));
      writeFile("enabled = false");
      config.read();
      assertEquals(5, config.getInt(powerSetting));
      assertFalse(config.getBoolean(enabledSetting));
   }

   @Test
   void savedValuesRoundTripThroughARestart() throws IOException{
      ConfigManager config = manager();
      power.setValue(3);
      speed.setValue(0.125);
      volume.setValue(0.25f);
      enabled.setValue(false);
      greeting.setValue("hello world = everyone");
      mode.setValue(Mode.THIRD);
      ids.setValue(List.of(9, 8, 7));
      config.save();

      newValues();
      ConfigManager reloaded = manager();
      assertEquals(3, reloaded.getInt(powerSetting));
      assertEquals(0.125, reloaded.getDouble(speedSetting));
      assertEquals(0.25f, reloaded.getFloat(volumeSetting));
      assertFalse(reloaded.getBoolean(enabledSetting));
      assertEquals("hello world = everyone", reloaded.getString(greetingSetting));
      assertEquals(Mode.THIRD, reloaded.getValue(modeSetting));
      assertEquals(List.of(9, 8, 7), reloaded.getIntList(idsSetting));
   }

   @Test
   void surroundingWhitespaceInStringsIsLost() throws IOException{
      ConfigManager config = manager();
      greeting.setValue("  padded  ");
      config.save();
      newValues();
      assertEquals("padded", manager().getString(greetingSetting));
   }

   @Test
   void emptyStringRoundTrips() throws IOException{
      ConfigManager config = manager();
      greeting.setValue("");
      config.save();
      assertTrue(readFile().contains("greeting = "));
      newValues();
      assertEquals("", manager().getString(greetingSetting));
   }

   @Test
   void onSetFiresForDefaultsThenFileValues() throws IOException{
      writeFile("maxPower = 7");
      List<Integer> seen = new ArrayList<>();
      power.setOnSet(seen::add);
      manager();
      assertEquals(List.of(5, 7), seen);
   }

   @Test
   void onSetDoesNotFireWhenTheFileIsMissing(){
      // Pins current behaviour: a missing file assigns the defaults directly
      List<Integer> seen = new ArrayList<>();
      power.setOnSet(seen::add);
      manager();
      assertEquals(List.of(), seen);
   }

   @Test
   void getValueLooksUpByName(){
      ConfigManager config = manager();
      assertEquals(5, config.getValue("maxPower"));
      assertEquals(5, config.getValue(powerSetting));
      assertNull(config.getValue("max_power"));
      assertNull(config.getValue("unknown"));
      assertEquals(7, config.values.size());
   }

   @Test
   void numericGettersConvertBetweenTypes(){
      ConfigManager config = manager();
      assertEquals(1, config.getInt(speedSetting));
      assertEquals(5.0f, config.getFloat(powerSetting));
      assertEquals(5.0, config.getDouble(powerSetting));
      assertEquals(0.5, config.getDouble(volumeSetting));
      assertEquals(1.5f, config.getFloat(speedSetting));
   }

   @Test
   void numericGettersParseStringValues(){
      ConfigManager config = manager();
      greeting.setValue("2.75");
      assertEquals(2, config.getInt(greetingSetting));
      assertEquals(2.75f, config.getFloat(greetingSetting));
      assertEquals(2.75, config.getDouble(greetingSetting));
   }

   @Test
   void gettersFallBackOnTheWrongType(){
      ConfigManager config = manager();
      assertFalse(config.getBoolean(powerSetting));
      assertEquals(0, config.getInt(enabledSetting));
      assertEquals(0.0f, config.getFloat(modeSetting));
      assertEquals(0.0, config.getDouble(idsSetting));
      assertEquals(List.of(), config.getList(powerSetting));
      // Non-numeric text is caught too
      assertEquals(0, config.getInt(greetingSetting));
      assertEquals(0.0, config.getDouble(greetingSetting));
   }

   @Test
   void getStringFormatsAnyValue(){
      ConfigManager config = manager();
      assertEquals("hello", config.getString(greetingSetting));
      assertEquals("5", config.getString(powerSetting));
      assertEquals("true", config.getString(enabledSetting));
      assertEquals("FIRST_MODE", config.getString(modeSetting));
      assertEquals("[1, 2]", config.getString(idsSetting));
   }

   @Test
   void gettersForAnUnregisteredSettingReturnFallbacks(){
      ConfigManager config = manager();
      IConfigSetting<?> missing = new ConfigSetting<>(new IntConfigValue("notRegistered", 4));
      assertNull(config.getValue(missing));
      assertEquals(0, config.getInt(missing));
      assertEquals(0.0f, config.getFloat(missing));
      assertEquals(0.0, config.getDouble(missing));
      assertFalse(config.getBoolean(missing));
      assertEquals("", config.getString(missing));
      assertEquals(List.of(), config.getList(missing));
      assertEquals(List.of(), config.getIntList(missing));
   }

   @Test
   void typedListGettersConvertElements() throws IOException{
      ListConfigValue<String, StringConfigValue> words = new ListConfigValue<>("words", List.of(), new StringConfigValue("word", ""));
      IConfigSetting<?> wordsSetting = new ConfigSetting<>(words);
      writeFile("words = 1, 2.9, x, TRUE, third, first");
      ConfigManager config = new ConfigManager(MOD_ID, "BorisLib Test", file.toAbsolutePath().toString(), registry(wordsSetting));
      assertEquals(List.of("1", "2.9", "x", "TRUE", "third", "first"), config.getStringList(wordsSetting));
      assertEquals(List.of(1, 2), config.getIntList(wordsSetting));
      assertEquals(List.of(1.0, 2.9), config.getDoubleList(wordsSetting));
      assertEquals(List.of(1.0f, 2.9f), config.getFloatList(wordsSetting));
      assertEquals(List.of(false, false, false, true, false, false), config.getBooleanList(wordsSetting));
      // Text elements match the Java name, so "first" (FIRST_MODE's serialized name) is skipped
      assertEquals(List.of(Mode.THIRD), config.getEnumList(wordsSetting, Mode.class));
   }

   @Test
   void enumListGetterKeepsEnumElements() throws IOException{
      ListConfigValue<Mode, EnumConfigValue<Mode>> modes = new ListConfigValue<>("modes", List.of(), new EnumConfigValue<>("mode", Mode.FIRST_MODE, Mode.class));
      IConfigSetting<?> modesSetting = new ConfigSetting<>(modes);
      writeFile("modes = second, THIRD");
      ConfigManager config = new ConfigManager(MOD_ID, "BorisLib Test", file.toAbsolutePath().toString(), registry(modesSetting));
      assertEquals(List.of(Mode.SECOND_MODE, Mode.THIRD), config.getEnumList(modesSetting, Mode.class));
      assertEquals(List.of("SECOND_MODE", "THIRD"), config.getStringList(modesSetting));
      assertEquals(List.of(), config.getIntList(modesSetting));
   }

   @Test
   void commandTreeWithSubcommand() throws CommandSyntaxException{
      CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
      dispatcher.register(manager().generateCommand("borislibtest", "config"));
      CommandNode<CommandSourceStack> root = dispatcher.getRoot().getChild("borislibtest");
      assertNotNull(root);
      assertNull(root.getCommand());
      assertEquals(Set.of("config"), childNames(root));

      CommandNode<CommandSourceStack> config = root.getChild("config");
      assertNotNull(config.getCommand());
      assertEquals(Set.of("maxPower", "speedFactor", "volume", "enabled", "greeting", "mode", "ids", "reset", "resetAll"), childNames(config));

      CommandNode<CommandSourceStack> reset = config.getChild("reset");
      assertNull(reset.getCommand());
      assertEquals(Set.of("maxPower", "speedFactor", "volume", "enabled", "greeting", "mode", "ids"), childNames(reset));
      for(CommandNode<CommandSourceStack> child : reset.getChildren()){
         assertNotNull(child.getCommand());
         assertTrue(child.getChildren().isEmpty());
      }

      CommandNode<CommandSourceStack> resetAll = config.getChild("resetAll");
      assertNotNull(resetAll.getCommand());
      assertTrue(resetAll.getChildren().isEmpty());

      CommandNode<CommandSourceStack> powerNode = config.getChild("maxPower");
      assertNotNull(powerNode.getCommand());
      assertEquals(Set.of("maxPower"), childNames(powerNode));
      ArgumentCommandNode<CommandSourceStack, ?> powerArg = assertInstanceOf(ArgumentCommandNode.class, powerNode.getChild("maxPower"));
      assertNotNull(powerArg.getCommand());
      assertNotNull(powerArg.getCustomSuggestions());
      assertTrue(powerArg.getChildren().isEmpty());
      // The argument carries the setting's limits
      assertEquals(10, powerArg.getType().parse(new StringReader("10")));
      assertThrows(CommandSyntaxException.class, () -> powerArg.getType().parse(new StringReader("11")));
   }

   @Test
   void commandTreeWithoutSubcommand(){
      CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
      dispatcher.register(manager().generateCommand("borislibtest", ""));
      CommandNode<CommandSourceStack> root = dispatcher.getRoot().getChild("borislibtest");
      assertNotNull(root.getCommand());
      assertEquals(Set.of("maxPower", "speedFactor", "volume", "enabled", "greeting", "mode", "ids", "reset", "resetAll"), childNames(root));
      assertEquals(7, root.getChild("reset").getChildren().size());
   }

   @Test
   void blankSubcommandCountsAsNone(){
      CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
      dispatcher.register(manager().generateCommand("borislibtest", "   "));
      CommandNode<CommandSourceStack> root = dispatcher.getRoot().getChild("borislibtest");
      assertNotNull(root.getCommand());
      assertNotNull(root.getChild("resetAll"));
      assertNull(root.getChild("   "));
   }

   @Test
   void everyArgumentUsesItsValuesArgumentType() throws CommandSyntaxException{
      CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
      dispatcher.register(manager().generateCommand("borislibtest", ""));
      CommandNode<CommandSourceStack> root = dispatcher.getRoot().getChild("borislibtest");
      assertEquals(true, ((ArgumentCommandNode<CommandSourceStack, ?>) root.getChild("enabled").getChild("enabled")).getType().parse(new StringReader("true")));
      assertEquals("hi you", ((ArgumentCommandNode<CommandSourceStack, ?>) root.getChild("greeting").getChild("greeting")).getType().parse(new StringReader("hi you")));
      assertEquals("second", ((ArgumentCommandNode<CommandSourceStack, ?>) root.getChild("mode").getChild("mode")).getType().parse(new StringReader("second")));
      assertEquals("1, 2", ((ArgumentCommandNode<CommandSourceStack, ?>) root.getChild("ids").getChild("ids")).getType().parse(new StringReader("1, 2")));
      assertThrows(CommandSyntaxException.class, () -> ((ArgumentCommandNode<CommandSourceStack, ?>) root.getChild("volume").getChild("volume")).getType().parse(new StringReader("1.5")));
   }
}
