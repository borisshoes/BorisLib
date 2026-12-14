package net.borisshoes.borislib.datastorage;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PlayerObjectStoreTest {

   @TempDir
   Path worldRoot;
   private Path dir;
   private UUID player;
   private DataKey<TestData> key;
   private DataKey<TestData> other;

   @BeforeAll
   static void bootstrap(){
      TestServer.bootstrap();
   }

   @BeforeEach
   void setUp(){
      TestServer.install();
      dir = worldRoot.resolve("players").resolve("borislib");
      player = UUID.randomUUID();
      key = DataKey.ofPlayer(TestData.uniqueId("player"), u -> new TestData(42, "default"));
      other = DataKey.ofPlayer(TestData.uniqueId("player"), u -> new TestData(0, "other"));
   }

   @AfterEach
   void tearDown(){
      TestServer.uninstall();
   }

   private Path main(){
      return dir.resolve(player + ".dat");
   }

   private Path old(){
      return dir.resolve(player + ".dat_old");
   }

   private Path temp(){
      return dir.resolve(player + ".dat_tmp");
   }

   private CompoundTag root(DataKey<?> k, CompoundTag data){
      return NbtFiles.root(k.modId(), k.key(), data);
   }

   private static CompoundTag stored(CompoundTag root, DataKey<?> k){
      return root.getCompoundOrEmpty(k.modId()).getCompoundOrEmpty(k.key());
   }

   private static CompoundTag stash(CompoundTag root, DataKey<?> k){
      return root.getCompoundOrEmpty(k.modId()).getCompoundOrEmpty(k.key() + DataKey.UNDECODABLE_SUFFIX);
   }

   @Test
   void createsThePlayerFolderUnderTheWorld(){
      new PlayerObjectStore(worldRoot);
      assertTrue(Files.isDirectory(dir));
   }

   @Test
   void unknownPlayerGetsTheDefaultAndNoFileUntilSaved() throws Exception{
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      TestData data = store.getLive(player, key);
      assertEquals(42, data.value);
      assertSame(data, store.getLive(player, key));
      assertFalse(Files.exists(main()));
      store.save(player);
      assertEquals(root(key, TestData.tag(42, "default")), NbtFiles.read(main()));
   }

   @Test
   void savedValuesLoadInANewStore(){
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.getLive(player, key).value = 7;
      store.setLive(player, other, new TestData(3, "three"));
      store.save(player);

      PlayerObjectStore reopened = new PlayerObjectStore(worldRoot);
      assertEquals(7, reopened.getLive(player, key).value);
      assertEquals("three", reopened.getLive(player, other).name);
   }

   @Test
   void unchangedSaveIsSkipped() throws Exception{
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.getLive(player, key);
      store.save(player);
      byte[] written = Files.readAllBytes(main());
      store.save(player);
      store.save(player);
      assertFalse(Files.exists(old()));
      assertArrayEquals(written, Files.readAllBytes(main()));
   }

   @Test
   void unchangedDataLoadedFromDiskIsNotRewritten() throws Exception{
      NbtFiles.write(main(), root(key, TestData.tag(5, "five")));
      byte[] onDisk = Files.readAllBytes(main());
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      assertEquals(5, store.getLive(player, key).value);
      store.save(player);
      assertFalse(Files.exists(old()));
      assertArrayEquals(onDisk, Files.readAllBytes(main()));
   }

   @Test
   void changedSaveRotatesThePreviousFileToDatOld() throws Exception{
      NbtFiles.write(main(), root(key, TestData.tag(5, "five")));
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.getLive(player, key).value = 6;
      store.save(player);
      assertEquals(root(key, TestData.tag(6, "five")), NbtFiles.read(main()));
      assertEquals(root(key, TestData.tag(5, "five")), NbtFiles.read(old()));
      assertFalse(Files.exists(temp()));

      store.getLive(player, key).value = 7;
      store.save(player);
      assertEquals(root(key, TestData.tag(6, "five")), NbtFiles.read(old()));
   }

   @Test
   void corruptMainFileRecoversFromDatOldAndIsRewrittenOnTheNextSave() throws Exception{
      CompoundTag good = root(key, TestData.tag(5, "five"));
      NbtFiles.write(old(), good);
      Files.write(main(), new byte[]{31, -117, 8, 0, 1, 2});
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      assertEquals(5, store.getLive(player, key).value);
      // Nothing changed, but the broken main file must not survive the save
      store.save(player);
      assertEquals(good, NbtFiles.read(main()));
      // The save rotates the broken main file over the good .dat_old, so the older copy is gone
      assertThrows(Exception.class, () -> NbtFiles.read(old()));
   }

   @Test
   void failedEncodeAfterRecoveringFromDatOldDropsTheKey() throws Exception{
      NbtFiles.write(old(), root(key, TestData.tag(5, "five")));
      Files.write(main(), new byte[]{31, -117, 8, 0, 1, 2});
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.getLive(player, key).throwOnWrite = true;
      store.save(player);
      // Suspected bug: lastSaved is null after a recovery from .dat_old, so there are no last saved bytes to keep. The
      // key is left out of the new main file and the rotation replaced .dat_old with the broken file, so its data is
      // gone from disk
      assertFalse(NbtFiles.read(main()).getCompoundOrEmpty(key.modId()).contains(key.key()));
      assertThrows(Exception.class, () -> NbtFiles.read(old()));
   }

   @Test
   void missingMainFileRecoversFromDatOld() throws Exception{
      NbtFiles.write(old(), root(key, TestData.tag(5, "five")));
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      assertEquals(5, store.getLive(player, key).value);
      store.save(player);
      assertEquals(root(key, TestData.tag(5, "five")), NbtFiles.read(main()));
   }

   @Test
   void leftoverTempFileFromACrashIsIgnoredAndReplaced() throws Exception{
      NbtFiles.write(main(), root(key, TestData.tag(5, "five")));
      // Crash while writing the temp file: it is truncated and the main file is untouched
      Files.write(temp(), new byte[]{31, -117, 8});
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      assertEquals(5, store.getLive(player, key).value);
      store.getLive(player, key).value = 6;
      store.save(player);
      assertFalse(Files.exists(temp()));
      assertEquals(root(key, TestData.tag(6, "five")), NbtFiles.read(main()));
      assertEquals(root(key, TestData.tag(5, "five")), NbtFiles.read(old()));
   }

   @Test
   void crashBetweenRotationAndRenameLoadsThePreviousSave() throws Exception{
      // Crash after main was moved to .dat_old but before the finished temp file was moved into place
      NbtFiles.write(old(), root(key, TestData.tag(5, "previous")));
      NbtFiles.write(temp(), root(key, TestData.tag(6, "newest")));
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      // The complete temp file is not considered, so the newest save is lost
      assertEquals("previous", store.getLive(player, key).name);
      store.save(player);
      assertEquals(root(key, TestData.tag(5, "previous")), NbtFiles.read(main()));
      assertFalse(Files.exists(temp()));
   }

   @Test
   void rawDataOfUnknownModsAndKeysPassesThroughUntouched() throws Exception{
      CompoundTag foreign = TestData.tag(1, "foreign");
      foreign.put("child", TestData.tag(2, "child"));
      CompoundTag root = root(key, TestData.tag(5, "five"));
      NbtFiles.with(root, key.modId(), "unregistered", foreign.copy());
      NbtFiles.with(root, "removed_mod", "data", foreign.copy());
      NbtFiles.write(main(), root);

      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.getLive(player, key).value = 6;
      store.save(player);
      CompoundTag saved = NbtFiles.read(main());
      assertEquals(TestData.tag(6, "five"), stored(saved, key));
      assertEquals(foreign, saved.getCompoundOrEmpty(key.modId()).getCompoundOrEmpty("unregistered"));
      assertEquals(foreign, saved.getCompoundOrEmpty("removed_mod").getCompoundOrEmpty("data"));
   }

   @Test
   void setLiveOnOneKeyKeepsTheOthersRaw() throws Exception{
      CompoundTag root = root(key, TestData.tag(5, "five"));
      NbtFiles.with(root, "removed_mod", "data", TestData.tag(1, "foreign"));
      NbtFiles.write(main(), root);
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.setLive(player, other, new TestData(3, "three"));
      store.save(player);
      CompoundTag expected = root.copy();
      NbtFiles.with(expected, other.modId(), other.key(), TestData.tag(3, "three"));
      assertEquals(expected, NbtFiles.read(main()));
   }

   @Test
   void setLiveReplacesStoredDataAndNullMeansDefault() throws Exception{
      NbtFiles.write(main(), root(key, TestData.tag(5, "five")));
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.setLive(player, key, null);
      assertEquals(42, store.getLive(player, key).value);
      store.save(player);
      assertEquals(root(key, TestData.tag(42, "default")), NbtFiles.read(main()));
   }

   @Test
   void undecodableDataIsStashedAndReplacedByTheDefault() throws Exception{
      CompoundTag poisoned = TestData.poisoned(3);
      NbtFiles.write(main(), root(key, poisoned.copy()));
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      assertEquals(42, store.getLive(player, key).value);
      store.save(player);
      CompoundTag saved = NbtFiles.read(main());
      assertEquals(TestData.tag(42, "default"), stored(saved, key));
      assertEquals(poisoned, stash(saved, key));
   }

   @Test
   void stashedDataIsKeptForeverAndNeverOverwritten() throws Exception{
      CompoundTag original = TestData.poisoned(3);
      NbtFiles.write(main(), root(key, original.copy()));
      PlayerObjectStore first = new PlayerObjectStore(worldRoot);
      first.getLive(player, key);
      first.save(player);

      // The replacement fails to decode as well
      CompoundTag saved = NbtFiles.read(main());
      NbtFiles.with(saved, key.modId(), key.key(), TestData.poisoned(99));
      NbtFiles.write(main(), saved);
      Files.deleteIfExists(old());
      PlayerObjectStore second = new PlayerObjectStore(worldRoot);
      assertEquals(42, second.getLive(player, key).value);
      second.save(player);
      assertEquals(original, stash(NbtFiles.read(main()), key));

      // A later session that decodes fine still keeps it
      PlayerObjectStore third = new PlayerObjectStore(worldRoot);
      third.getLive(player, key).value = 1;
      third.save(player);
      assertEquals(original, stash(NbtFiles.read(main()), key));
   }

   @Test
   void undecodableKeyIsRecoveredFromDatOld() throws Exception{
      CompoundTag poisoned = TestData.poisoned(3);
      NbtFiles.write(main(), root(key, poisoned.copy()));
      NbtFiles.write(old(), root(key, TestData.tag(7, "older")));
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      TestData data = store.getLive(player, key);
      assertEquals(7, data.value);
      assertEquals("older", data.name);
      store.save(player);
      CompoundTag saved = NbtFiles.read(main());
      assertEquals(TestData.tag(7, "older"), stored(saved, key));
      assertEquals(poisoned, stash(saved, key));
   }

   @Test
   void failedEncodeKeepsTheLastSavedBytes() throws Exception{
      CompoundTag root = root(key, TestData.tag(5, "five"));
      NbtFiles.with(root, other.modId(), other.key(), TestData.tag(1, "other"));
      NbtFiles.write(main(), root);
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      TestData data = store.getLive(player, key);
      data.value = 6;
      data.throwOnWrite = true;
      store.getLive(player, other).value = 2;
      store.save(player);
      CompoundTag saved = NbtFiles.read(main());
      assertEquals(TestData.tag(5, "five"), stored(saved, key));
      assertEquals(TestData.tag(2, "other"), stored(saved, other));
   }

   @Test
   void failedEncodeKeepsTheNewestSaveOfThisSession() throws Exception{
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      TestData data = store.getLive(player, key);
      data.value = 6;
      store.save(player);
      data.value = 7;
      data.throwOnWrite = true;
      store.getLive(player, other).value = 2;
      store.save(player);
      assertEquals(TestData.tag(6, "default"), stored(NbtFiles.read(main()), key));
   }

   @Test
   void failedEncodeWithoutAnyPriorValueOnlyDropsThatKey() throws Exception{
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.getLive(player, key).throwOnWrite = true;
      store.getLive(player, other).value = 2;
      store.save(player);
      CompoundTag saved = NbtFiles.read(main());
      assertFalse(saved.getCompoundOrEmpty(key.modId()).contains(key.key()));
      assertEquals(TestData.tag(2, "other"), stored(saved, other));
   }

   @Test
   void emptyEncodeDropsTheKeySoItLoadsAsTheDefault() throws Exception{
      NbtFiles.write(main(), root(key, TestData.tag(5, "five")));
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.getLive(player, key).writeNothing = true;
      store.getLive(player, other).value = 2;
      store.save(player);
      assertFalse(NbtFiles.read(main()).getCompoundOrEmpty(key.modId()).contains(key.key()));
      assertEquals(42, new PlayerObjectStore(worldRoot).getLive(player, key).value);
   }

   @Test
   void tagsAModKeepsAndMutatesAfterSavingAreStillDetectedAsChanges() throws Exception{
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      TestData data = store.getLive(player, key);
      data.kept = new CompoundTag();
      data.kept.putInt("x", 1);
      store.save(player);
      data.kept.putInt("x", 2);
      store.save(player);
      assertEquals(2, stored(NbtFiles.read(main()), key).getCompoundOrEmpty("kept").getIntOr("x", 0));
   }

   @Test
   void hasNeverCreatesADefault() throws Exception{
      CompoundTag root = root(key, TestData.tag(5, "five"));
      NbtFiles.write(main(), root);
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      assertTrue(store.has(player, key));
      assertFalse(store.has(player, other));
      assertFalse(store.has(player, other));
      store.getLive(player, other);
      assertTrue(store.has(player, other));
      assertTrue(store.has(player, key));
   }

   @Test
   void peekReadsADetachedCopyWithoutCaching() throws Exception{
      NbtFiles.write(main(), root(key, TestData.tag(5, "five")));
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      TestData peeked = store.peek(player, key);
      assertEquals(5, peeked.value);
      assertFalse(store.snapshotAllObjects().containsKey(player));
      peeked.value = 6;
      TestData live = store.getLive(player, key);
      assertNotSame(peeked, live);
      assertEquals(5, live.value);
      // Once cached, peek returns the live object
      assertSame(live, store.peek(player, key));
   }

   @Test
   void peekOfMissingOrUndecodableDataGivesTheDefaultAndLeavesTheFileAlone() throws Exception{
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      assertEquals(42, store.peek(UUID.randomUUID(), key).value);
      NbtFiles.write(main(), root(key, TestData.poisoned(3)));
      byte[] onDisk = Files.readAllBytes(main());
      assertEquals(42, store.peek(player, key).value);
      assertArrayEquals(onDisk, Files.readAllBytes(main()));
   }

   @Test
   void saveKeyWritesOnlyThatKey() throws Exception{
      CompoundTag root = root(key, TestData.tag(5, "five"));
      NbtFiles.with(root, other.modId(), other.key(), TestData.tag(1, "other"));
      NbtFiles.write(main(), root);
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.getLive(player, key).value = 6;
      store.getLive(player, other).value = 2;
      store.saveKey(player, key);
      CompoundTag saved = NbtFiles.read(main());
      assertEquals(TestData.tag(6, "five"), stored(saved, key));
      assertEquals(TestData.tag(1, "other"), stored(saved, other));
      assertEquals(root, NbtFiles.read(old()));

      store.save(player);
      assertEquals(TestData.tag(2, "other"), stored(NbtFiles.read(main()), other));
   }

   @Test
   void saveKeyLeavesOutAStashMadeThisSessionUntilTheNextFullSave() throws Exception{
      CompoundTag poisoned = TestData.poisoned(3);
      NbtFiles.write(main(), root(key, poisoned.copy()));
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.getLive(player, key).value = 1;
      store.saveKey(player, key);
      CompoundTag saved = NbtFiles.read(main());
      assertEquals(TestData.tag(1, "default"), stored(saved, key));
      // Suspected bug: saveKey builds on the last file, which has no stash yet, so the undecodable original is only in
      // .dat_old until the next full save; a crash before then loses it
      assertFalse(saved.getCompoundOrEmpty(key.modId()).contains(key.key() + DataKey.UNDECODABLE_SUFFIX));
      store.save(player);
      assertEquals(poisoned, stash(NbtFiles.read(main()), key));
   }

   @Test
   void saveKeyWithoutAFileToBuildOnDoesAFullSave() throws Exception{
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.getLive(player, key).value = 6;
      store.getLive(player, other).value = 2;
      store.saveKey(player, key);
      CompoundTag saved = NbtFiles.read(main());
      assertEquals(TestData.tag(6, "default"), stored(saved, key));
      assertEquals(TestData.tag(2, "other"), stored(saved, other));
   }

   @Test
   void saveKeyOfAnUntouchedKeyWritesNothing() throws Exception{
      NbtFiles.write(main(), root(key, TestData.tag(5, "five")));
      byte[] onDisk = Files.readAllBytes(main());
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.preload(player);
      store.saveKey(player, key);
      assertArrayEquals(onDisk, Files.readAllBytes(main()));
      assertFalse(Files.exists(old()));
   }

   @Test
   void savingAnUnknownPlayerWritesNothing(){
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.save(player);
      store.saveKey(player, key);
      assertFalse(Files.exists(main()));
   }

   @Test
   void listsPlayersWithDataFilesOrInTheCache() throws Exception{
      UUID onDisk = UUID.randomUUID();
      UUID backupOnly = UUID.randomUUID();
      UUID tempOnly = UUID.randomUUID();
      UUID cached = UUID.randomUUID();
      NbtFiles.write(dir.resolve(onDisk + ".dat"), new CompoundTag());
      NbtFiles.write(dir.resolve(backupOnly + ".dat_old"), new CompoundTag());
      NbtFiles.write(dir.resolve(tempOnly + ".dat_tmp"), new CompoundTag());
      NbtFiles.write(dir.resolve("not-a-uuid.dat"), new CompoundTag());
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      store.getLive(cached, key);
      // A player whose main file is missing but whose .dat_old would still load is not listed
      assertEquals(Set.of(onDisk, cached), store.listAllStoredUuids());
   }

   @Test
   void snapshotAllObjectsHoldsEveryCachedPlayersLiveObjects(){
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      TestData data = store.getLive(player, key);
      assertSame(data, store.snapshotAllObjects().get(player).get(key.modId()).get(key.key()));
   }

   @Test
   void defaultFactoryReturningNullThrows(){
      DataKey<TestData> broken = DataKey.ofPlayer(TestData.uniqueId("player"), u -> null);
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      assertThrows(IllegalStateException.class, () -> store.getLive(player, broken));
   }

   @Test
   void filesFromTheLegacyFolderAreMigrated() throws Exception{
      Path legacy = worldRoot.resolve("data").resolve("borislib").resolve("players");
      NbtFiles.write(legacy.resolve(player + ".dat"), root(key, TestData.tag(5, "five")));
      NbtFiles.write(legacy.resolve(player + ".dat_old"), root(key, TestData.tag(4, "four")));
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      assertEquals(5, store.getLive(player, key).value);
      assertEquals(root(key, TestData.tag(4, "four")), NbtFiles.read(old()));
      assertFalse(Files.exists(legacy));
      assertFalse(Files.exists(worldRoot.resolve("data").resolve("borislib")));
   }

   @Test
   void legacyMigrationNeverOverwritesNewerFiles() throws Exception{
      Path legacy = worldRoot.resolve("data").resolve("borislib").resolve("players");
      NbtFiles.write(legacy.resolve(player + ".dat"), root(key, TestData.tag(1, "legacy")));
      NbtFiles.write(main(), root(key, TestData.tag(5, "current")));
      PlayerObjectStore store = new PlayerObjectStore(worldRoot);
      assertEquals("current", store.getLive(player, key).name);
      assertTrue(Files.exists(legacy.resolve(player + ".dat")));
   }
}
