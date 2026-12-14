package net.borisshoes.borislib.datastorage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class GlobalStateTest {
   private static final String UNDECODABLE = DataKey.UNDECODABLE_SUFFIX;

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
      disableBackups(tempDir);
      key = DataKey.ofGlobal(TestData.uniqueId("global"), () -> new TestData(42, "default"));
   }

   @AfterEach
   void tearDown() throws Exception{
      TestServer.uninstall();
      disableBackups(tempDir);
   }

   /** Points DataBackups at a world root that cannot hold a backup folder, which leaves it unavailable. */
   static void disableBackups(Path tempDir) throws Exception{
      Path notADirectory = tempDir.resolve("not_a_directory");
      if(!Files.exists(notADirectory)) Files.writeString(notADirectory, "");
      DataBackups.init(notADirectory);
      assertFalse(DataBackups.available());
   }

   private static GlobalState load(CompoundTag root){
      return GlobalState.CODEC.parse(NbtOps.INSTANCE, root).getOrThrow();
   }

   private static CompoundTag encode(GlobalState state){
      return (CompoundTag) GlobalState.CODEC.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
   }

   private CompoundTag stored(CompoundTag root){
      return root.getCompoundOrEmpty(key.modId()).getCompoundOrEmpty(key.key());
   }

   private CompoundTag stash(CompoundTag root){
      return root.getCompoundOrEmpty(key.modId()).getCompoundOrEmpty(key.key() + UNDECODABLE);
   }

   @Test
   void storedValueIsDecodedLazilyOnFirstAccess(){
      GlobalState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      assertTrue(state.map().get(key.modId()).containsKey(key.key()));
      TestData data = state.getLive(key);
      assertEquals(5, data.value);
      assertEquals("five", data.name);
      assertFalse(state.map().containsKey(key.modId()));
   }

   @Test
   void getLiveReturnsTheSameObjectEveryTime(){
      GlobalState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      assertSame(state.getLive(key), state.getLive(key));
   }

   @Test
   void missingValueUsesTheDefaultFactory(){
      GlobalState state = load(new CompoundTag());
      TestData data = state.getLive(key);
      assertEquals(42, data.value);
      assertEquals(TestData.tag(42, "default"), stored(encode(state)));
   }

   @Test
   void valuesRoundTripThroughTheCodec(){
      GlobalState state = new GlobalState();
      state.setLive(key, new TestData(9, "nine"));
      TestData data = load(encode(state)).getLive(key);
      assertEquals(9, data.value);
      assertEquals("nine", data.name);
   }

   @Test
   void mutationsOfTheLiveObjectAreSaved(){
      GlobalState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      state.getLive(key).value = 6;
      assertEquals(TestData.tag(6, "five"), stored(encode(state)));
   }

   @Test
   void rawDataOfUnknownModsAndKeysPassesThroughUntouched(){
      CompoundTag foreign = TestData.tag(1, "foreign");
      foreign.put("child", TestData.tag(2, "child"));
      CompoundTag root = NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five"));
      NbtFiles.with(root, key.modId(), "unregistered", foreign.copy());
      NbtFiles.with(root, "removed_mod", "data", foreign.copy());
      GlobalState state = load(root);
      state.getLive(key).value = 6;
      CompoundTag saved = encode(state);
      assertEquals(foreign, saved.getCompoundOrEmpty(key.modId()).getCompoundOrEmpty("unregistered"));
      assertEquals(foreign, saved.getCompoundOrEmpty("removed_mod").getCompoundOrEmpty("data"));
      assertEquals(1, saved.getCompoundOrEmpty("removed_mod").size());
   }

   @Test
   void untouchedStateSavesExactlyWhatItLoaded(){
      CompoundTag root = NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five"));
      NbtFiles.with(root, "removed_mod", "data", TestData.tag(1, "foreign"));
      assertEquals(root, encode(load(root.copy())));
   }

   @Test
   void undecodableDataIsStashedAndReplacedByTheDefault(){
      CompoundTag poisoned = TestData.poisoned(3);
      GlobalState state = load(NbtFiles.root(key.modId(), key.key(), poisoned.copy()));
      TestData data = state.getLive(key);
      assertEquals(42, data.value);
      CompoundTag saved = encode(state);
      assertEquals(TestData.tag(42, "default"), stored(saved));
      assertEquals(poisoned, stash(saved));
   }

   @Test
   void stashedDataIsKeptForeverAndNeverOverwritten(){
      CompoundTag original = TestData.poisoned(3);
      GlobalState first = load(NbtFiles.root(key.modId(), key.key(), original.copy()));
      first.getLive(key);
      CompoundTag saved = encode(first);

      // The replacement fails to decode as well: the first stash wins
      NbtFiles.with(saved, key.modId(), key.key(), TestData.poisoned(99));
      GlobalState second = load(saved);
      assertEquals(42, second.getLive(key).value);
      saved = encode(second);
      assertEquals(original, stash(saved));

      // Untouched, then successfully decoded: still kept
      saved = encode(load(saved));
      assertEquals(original, stash(saved));
      GlobalState fourth = load(saved);
      assertEquals(42, fourth.getLive(key).value);
      assertEquals(original, stash(encode(fourth)));
   }

   @Test
   void dataIsStashedRatherThanLostWhenNoServerIsSet(){
      TestServer.uninstall();
      CompoundTag original = TestData.tag(5, "five");
      GlobalState state = load(NbtFiles.root(key.modId(), key.key(), original.copy()));
      assertEquals(42, state.getLive(key).value);
      assertEquals(original, stash(encode(state)));
   }

   @Test
   void failedEncodeKeepsTheLoadedBytes(){
      GlobalState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      TestData data = state.getLive(key);
      data.value = 6;
      data.throwOnWrite = true;
      assertEquals(TestData.tag(5, "five"), stored(encode(state)));
   }

   @Test
   void failedEncodeKeepsTheLastGoodSaveOfThisSession(){
      GlobalState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      TestData data = state.getLive(key);
      data.value = 6;
      encode(state);
      data.value = 7;
      data.throwOnWrite = true;
      assertEquals(TestData.tag(6, "five"), stored(encode(state)));
   }

   @Test
   void failedEncodeAfterAnEmptySaveFallsBackToTheLoadedBytes(){
      GlobalState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      TestData data = state.getLive(key);
      data.writeNothing = true;
      assertTrue(stored(encode(state)).isEmpty());
      data.writeNothing = false;
      data.throwOnWrite = true;
      // Suspected bug: previousFor skips the empty last save and resurrects the value loaded at startup; the last
      // saved value was the empty tag
      assertEquals(TestData.tag(5, "five"), stored(encode(state)));
   }

   @Test
   void failedEncodeWithoutAnyPriorValueOnlyDropsThatKey(){
      DataKey<TestData> other = DataKey.ofGlobal(TestData.uniqueId("global"), TestData::new);
      GlobalState state = new GlobalState();
      TestData broken = new TestData(1, "broken");
      broken.throwOnWrite = true;
      state.setLive(key, broken);
      state.setLive(other, new TestData(2, "fine"));
      CompoundTag saved = encode(state);
      assertFalse(saved.getCompoundOrEmpty(key.modId()).contains(key.key()));
      assertEquals(TestData.tag(2, "fine"), saved.getCompoundOrEmpty(other.modId()).getCompoundOrEmpty(other.key()));
   }

   @Test
   void emptyEncodeIsSavedAsEmptyInsteadOfResurrectingOldData(){
      GlobalState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      state.getLive(key).writeNothing = true;
      CompoundTag saved = encode(state);
      assertTrue(saved.getCompoundOrEmpty(key.modId()).contains(key.key()));
      assertTrue(stored(saved).isEmpty());
      // An empty tag loads back as a fresh read of nothing, not the old value
      assertEquals(0, load(saved).getLive(key).value);
   }

   @Test
   void setLiveReplacesTheStoredValue(){
      GlobalState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      TestData replacement = new TestData(8, "eight");
      state.setLive(key, replacement);
      assertSame(replacement, state.getLive(key));
      assertEquals(TestData.tag(8, "eight"), stored(encode(state)));
   }

   @Test
   void setLiveNullStoresTheDefault(){
      GlobalState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      state.setLive(key, null);
      assertEquals(42, state.getLive(key).value);
   }

   @Test
   void defaultFactoryReturningNullThrows(){
      DataKey<TestData> broken = DataKey.ofGlobal(TestData.uniqueId("global"), () -> null);
      assertThrows(IllegalStateException.class, () -> new GlobalState().getLive(broken));
   }

   @Test
   void dirtyCallbackMarksTheStateDirty(){
      GlobalState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      assertFalse(state.isDirty());
      TestData data = state.getLive(key);
      assertTrue(state.isDirty());
      state.setDirty(false);
      data.markDirty();
      assertTrue(state.isDirty());

      TestData replacement = new TestData();
      state.setLive(key, replacement);
      state.setDirty(false);
      replacement.markDirty();
      assertTrue(state.isDirty());
   }

   @Test
   void malformedRootsLoadWhatTheyCan(){
      assertTrue(GlobalState.CODEC.parse(NbtOps.INSTANCE, IntTag.valueOf(1)).getOrThrow().isEmptyState());
      CompoundTag root = NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five"));
      root.putInt("not_a_mod", 1);
      root.getCompoundOrEmpty(key.modId()).putString("not_a_key", "x");
      GlobalState state = load(root);
      assertEquals(5, state.getLive(key).value);
      assertFalse(state.isEmptyState());
   }

   @Test
   void emptyLoadedStateHealsFromBackupOnFirstAccess(){
      DataBackups.init(tempDir);
      DataBackups.write(DataBackups.globalName(), NbtFiles.root(key.modId(), key.key(), TestData.tag(8, "backup")));
      GlobalState state = new GlobalState();
      assertTrue(state.isEmptyState());
      assertEquals(8, state.getLive(key).value);
      assertTrue(state.isDirty());
   }

   @Test
   void ensureRestoredHealsBeforeAnyAccess(){
      DataBackups.init(tempDir);
      CompoundTag backup = NbtFiles.root("removed_mod", "data", TestData.tag(8, "backup"));
      DataBackups.write(DataBackups.globalName(), backup);
      GlobalState state = new GlobalState();
      state.ensureRestored();
      assertFalse(state.isEmptyState());
      assertEquals(backup, encode(state));
   }

   @Test
   void nonEmptyStateIgnoresTheBackup(){
      DataBackups.init(tempDir);
      DataBackups.write(DataBackups.globalName(), NbtFiles.root(key.modId(), key.key(), TestData.tag(8, "backup")));
      GlobalState state = load(NbtFiles.root(key.modId(), key.key(), TestData.tag(5, "five")));
      assertEquals(5, state.getLive(key).value);
   }

   @Test
   void healIsOnlyAttemptedOnce(){
      DataBackups.init(tempDir);
      GlobalState state = new GlobalState();
      state.ensureRestored();
      DataBackups.write(DataBackups.globalName(), NbtFiles.root(key.modId(), key.key(), TestData.tag(8, "backup")));
      assertEquals(42, state.getLive(key).value);
   }

   @Test
   void emptyLoadedStateStaysEmptyWithoutBackups(){
      GlobalState state = new GlobalState();
      state.ensureRestored();
      assertTrue(state.isEmptyState());
      assertEquals(new CompoundTag(), encode(state));
   }
}
