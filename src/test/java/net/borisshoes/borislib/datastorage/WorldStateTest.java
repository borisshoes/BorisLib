package net.borisshoes.borislib.datastorage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class WorldStateTest {

   @TempDir
   Path tempDir;
   private DataKey<TestData> key;

   @BeforeAll
   static void bootstrap(){
      TestServer.bootstrap();
   }

   @BeforeEach
   void setUp() throws Exception{
      TestServer.install();
      GlobalStateTest.disableBackups(tempDir);
      key = DataKey.ofWorld(TestData.uniqueId("world"), w -> new TestData(42, w.identifier().toString()));
   }

   @AfterEach
   void tearDown() throws Exception{
      TestServer.uninstall();
      GlobalStateTest.disableBackups(tempDir);
   }

   private static WorldState load(CompoundTag root){
      return WorldState.CODEC.parse(NbtOps.INSTANCE, root).getOrThrow();
   }

   private static CompoundTag encode(WorldState state){
      return (CompoundTag) WorldState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
   }

   private CompoundTag stored(CompoundTag root){
      return root.getCompoundOrEmpty(key.modId()).getCompoundOrEmpty(key.key());
   }

   @Test
   void storedValueIsDecodedLazily(){
      WorldState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      assertTrue(state.map().get(key.modId()).containsKey(key.key()));
      TestData data = state.getLive(Level.NETHER, key);
      assertEquals(5, data.value);
      assertSame(data, state.getLive(Level.NETHER, key));
      assertFalse(state.map().containsKey(key.modId()));
   }

   @Test
   void defaultFactoryReceivesTheDimension(){
      WorldState state = new WorldState();
      assertEquals("minecraft:the_end", state.getLive(Level.END, key).name);
      state.setLive(Level.NETHER, key, null);
      assertEquals("minecraft:the_nether", state.getLive(Level.NETHER, key).name);
   }

   @Test
   void valuesRoundTripThroughTheCodec(){
      WorldState state = new WorldState();
      state.setLive(Level.OVERWORLD, key, new TestData(9, "nine"));
      TestData data = load(encode(state)).getLive(Level.OVERWORLD, key);
      assertEquals(9, data.value);
      assertEquals("nine", data.name);
   }

   @Test
   void rawDataOfUnknownModsPassesThroughUntouched(){
      CompoundTag foreign = TestData.tag(1, "foreign");
      CompoundTag root = NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five"));
      NbtFiles.with(root, key.modId(), "unregistered", foreign.copy());
      NbtFiles.with(root, "removed_mod", "data", foreign.copy());
      WorldState state = load(root);
      state.getLive(Level.OVERWORLD, key).value = 6;
      CompoundTag saved = encode(state);
      assertEquals(TestData.tag(6, "five"), stored(saved));
      assertEquals(foreign, saved.getCompoundOrEmpty(key.modId()).getCompoundOrEmpty("unregistered"));
      assertEquals(foreign, saved.getCompoundOrEmpty("removed_mod").getCompoundOrEmpty("data"));
   }

   @Test
   void undecodableDataIsStashedAndReplacedByTheDefault(){
      CompoundTag poisoned = TestData.poisoned(3);
      WorldState state = load(NbtFiles.root(key.modId(), key.key(), poisoned.copy()));
      assertEquals(42, state.getLive(Level.OVERWORLD, key).value);
      CompoundTag saved = encode(state);
      assertEquals(TestData.tag(42, "minecraft:overworld"), stored(saved));
      assertEquals(poisoned, saved.getCompoundOrEmpty(key.modId()).getCompoundOrEmpty(key.key() + DataKey.UNDECODABLE_SUFFIX));

      NbtFiles.with(saved, key.modId(), key.key(), TestData.poisoned(99));
      WorldState second = load(saved);
      second.getLive(Level.OVERWORLD, key);
      assertEquals(poisoned, encode(second).getCompoundOrEmpty(key.modId()).getCompoundOrEmpty(key.key() + DataKey.UNDECODABLE_SUFFIX));
   }

   @Test
   void failedEncodeKeepsTheLastSavedBytes(){
      WorldState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      TestData data = state.getLive(Level.OVERWORLD, key);
      data.value = 6;
      data.throwOnWrite = true;
      assertEquals(TestData.tag(5, "five"), stored(encode(state)));
      data.throwOnWrite = false;
      encode(state);
      data.value = 7;
      data.throwOnWrite = true;
      assertEquals(TestData.tag(6, "five"), stored(encode(state)));
   }

   @Test
   void emptyEncodeIsSavedAsEmpty(){
      WorldState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      state.getLive(Level.OVERWORLD, key).writeNothing = true;
      CompoundTag saved = encode(state);
      assertTrue(saved.getCompoundOrEmpty(key.modId()).contains(key.key()));
      assertTrue(stored(saved).isEmpty());
   }

   @Test
   void failedEncodeAfterAnEmptySaveKeepsTheEmptySave(){
      WorldState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      TestData data = state.getLive(Level.OVERWORLD, key);
      data.writeNothing = true;
      assertTrue(stored(encode(state)).isEmpty());
      data.writeNothing = false;
      data.throwOnWrite = true;
      // The last saved value is the empty tag, not the value loaded at startup
      assertTrue(stored(encode(state)).isEmpty());
   }

   @Test
   void dirtyCallbackMarksTheStateDirty(){
      WorldState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      TestData data = state.getLive(Level.OVERWORLD, key);
      state.setDirty(false);
      data.markDirty();
      assertTrue(state.isDirty());
   }

   @Test
   void emptyLoadedStateHealsFromItsOwnDimensionsBackup(){
      DataBackups.init(tempDir);
      DataBackups.write(DataBackups.worldName(Level.NETHER), NbtFiles.root(key.modId(), key.key(), TestData.tag(8, "nether backup")));
      WorldState overworld = new WorldState();
      assertEquals(42, overworld.getLive(Level.OVERWORLD, key).value);
      WorldState nether = new WorldState();
      assertEquals(8, nether.getLive(Level.NETHER, key).value);
      assertTrue(nether.isDirty());
   }

   @Test
   void ensureRestoredHealsBeforeAnyAccess(){
      DataBackups.init(tempDir);
      CompoundTag backup = NbtFiles.root("removed_mod", "data", TestData.tag(8, "backup"));
      DataBackups.write(DataBackups.worldName(Level.END), backup);
      WorldState state = new WorldState();
      state.ensureRestored(Level.END);
      assertEquals(backup, encode(state));
   }

   @Test
   void nonEmptyStateIgnoresTheBackup(){
      DataBackups.init(tempDir);
      DataBackups.write(DataBackups.worldName(Level.OVERWORLD), NbtFiles.root(key.modId(), key.key(), TestData.tag(8, "backup")));
      WorldState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      assertEquals(5, state.getLive(Level.OVERWORLD, key).value);
   }
}
