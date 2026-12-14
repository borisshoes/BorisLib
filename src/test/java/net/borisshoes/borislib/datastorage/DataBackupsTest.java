package net.borisshoes.borislib.datastorage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class DataBackupsTest {
   private static final String NAME = "test_backup";

   @TempDir
   Path tempDir;
   private Path dir;

   @BeforeAll
   static void bootstrap(){
      TestServer.bootstrap();
   }

   @BeforeEach
   void setUp(){
      DataBackups.init(tempDir);
      dir = tempDir.resolve("data").resolve("borislib_backups");
   }

   @AfterEach
   void tearDown() throws Exception{
      DataBackups.flush();
      GlobalStateTest.disableBackups(tempDir);
   }

   private Path main(){
      return dir.resolve(NAME + ".dat");
   }

   private Path old(){
      return dir.resolve(NAME + ".dat_old");
   }

   private Path temp(){
      return dir.resolve(NAME + ".dat_tmp");
   }

   @Test
   void initCreatesTheBackupFolderUnderTheWorld(){
      assertTrue(DataBackups.available());
      assertTrue(Files.isDirectory(dir));
   }

   @Test
   void unavailableBackupsDoNothing() throws Exception{
      GlobalStateTest.disableBackups(tempDir);
      DataBackups.write(NAME, TestData.tag(1, "a"));
      DataBackups.writeAsync(NAME, TestData.tag(1, "a"));
      assertNull(DataBackups.read(NAME));
      assertFalse(Files.exists(main()));
   }

   @Test
   void fileNamesArePinned(){
      assertEquals("borislib_global", DataBackups.globalName());
      assertEquals("borislib_world.minecraft_overworld", DataBackups.worldName(Level.OVERWORLD));
      assertEquals("borislib_world.minecraft_the_nether", DataBackups.worldName(Level.NETHER));
      ResourceKey<Level> custom = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("my-mod", "deep/dark.place"));
      assertEquals("borislib_world.my-mod_deep_dark.place", DataBackups.worldName(custom));
   }

   @Test
   void writeThenReadRoundTrips() throws Exception{
      CompoundTag root = NbtFiles.root("mod", "key", TestData.tag(1, "a"));
      DataBackups.write(NAME, root);
      assertEquals(root, DataBackups.read(NAME));
      assertEquals(root, NbtFiles.read(main()));
      assertFalse(Files.exists(old()));
      assertFalse(Files.exists(temp()));
   }

   @Test
   void emptyTagIsWrittenAndReadBackAsEmpty(){
      DataBackups.write(NAME, new CompoundTag());
      assertEquals(new CompoundTag(), DataBackups.read(NAME));
   }

   @Test
   void nullTagIsIgnored(){
      DataBackups.write(NAME, null);
      DataBackups.writeAsync(NAME, null);
      assertFalse(Files.exists(main()));
   }

   @Test
   void eachWriteRotatesThePreviousFileToDatOld() throws Exception{
      DataBackups.write(NAME, TestData.tag(1, "first"));
      DataBackups.write(NAME, TestData.tag(2, "second"));
      assertEquals(TestData.tag(2, "second"), NbtFiles.read(main()));
      assertEquals(TestData.tag(1, "first"), NbtFiles.read(old()));
      DataBackups.write(NAME, TestData.tag(3, "third"));
      assertEquals(TestData.tag(2, "second"), NbtFiles.read(old()));
   }

   @Test
   void corruptMainFileFallsBackToDatOld() throws Exception{
      DataBackups.write(NAME, TestData.tag(1, "first"));
      DataBackups.write(NAME, TestData.tag(2, "second"));
      Files.write(main(), new byte[]{1, 2, 3, 4});
      assertEquals(TestData.tag(1, "first"), DataBackups.read(NAME));
   }

   @Test
   void missingMainFileFallsBackToDatOld() throws Exception{
      DataBackups.write(NAME, TestData.tag(1, "first"));
      DataBackups.write(NAME, TestData.tag(2, "second"));
      Files.delete(main());
      assertEquals(TestData.tag(1, "first"), DataBackups.read(NAME));
   }

   @Test
   void bothFilesUnreadableReadsNull() throws Exception{
      assertNull(DataBackups.read(NAME));
      Files.write(main(), new byte[]{1, 2, 3});
      Files.write(old(), new byte[]{4, 5, 6});
      assertNull(DataBackups.read(NAME));
   }

   @Test
   void leftoverTempFileFromACrashIsIgnoredAndReplaced() throws Exception{
      DataBackups.write(NAME, TestData.tag(1, "first"));
      // A crash mid-write leaves a truncated temp file behind; the main file is untouched
      Files.write(temp(), new byte[]{31, -117, 8});
      assertEquals(TestData.tag(1, "first"), DataBackups.read(NAME));
      DataBackups.write(NAME, TestData.tag(2, "second"));
      assertEquals(TestData.tag(2, "second"), DataBackups.read(NAME));
      assertEquals(TestData.tag(1, "first"), NbtFiles.read(old()));
      assertFalse(Files.exists(temp()));
   }

   @Test
   void writeAsyncWritesOnceFlushed() throws Exception{
      CompoundTag root = NbtFiles.root("mod", "key", TestData.tag(1, "a"));
      DataBackups.writeAsync(NAME, root);
      DataBackups.flush();
      assertEquals(root, NbtFiles.read(main()));
   }

   @Test
   void writeAsyncSnapshotsTheTag() throws Exception{
      CompoundTag root = TestData.tag(1, "a");
      DataBackups.writeAsync(NAME, root);
      root.putInt("value", 2);
      DataBackups.flush();
      assertEquals(TestData.tag(1, "a"), NbtFiles.read(main()));
   }

   @Test
   void unchangedWriteAsyncDoesNotRotateAwayTheOlderCopy() throws Exception{
      DataBackups.writeAsync(NAME, TestData.tag(1, "first"));
      DataBackups.writeAsync(NAME, TestData.tag(2, "second"));
      DataBackups.writeAsync(NAME, TestData.tag(2, "second"));
      DataBackups.writeAsync(NAME, TestData.tag(2, "second"));
      DataBackups.flush();
      assertEquals(TestData.tag(2, "second"), NbtFiles.read(main()));
      assertEquals(TestData.tag(1, "first"), NbtFiles.read(old()));
   }

   @Test
   void writeAsyncWritesImmediatelyAfterFlush() throws Exception{
      DataBackups.flush();
      DataBackups.writeAsync(NAME, TestData.tag(1, "a"));
      assertEquals(TestData.tag(1, "a"), NbtFiles.read(main()));
   }

   @Test
   void initOnAnotherWorldForgetsWhatWasQueued() throws Exception{
      CompoundTag root = TestData.tag(1, "a");
      DataBackups.writeAsync(NAME, root);
      DataBackups.flush();
      Path otherWorld = tempDir.resolve("other_world");
      DataBackups.init(otherWorld);
      DataBackups.writeAsync(NAME, root);
      DataBackups.flush();
      assertEquals(root, NbtFiles.read(otherWorld.resolve("data").resolve("borislib_backups").resolve(NAME + ".dat")));
   }

   @Test
   void failedWriteIsRetriedByTheNextWriteAsync() throws Exception{
      // A directory where the temp file should go makes the write fail
      Files.createDirectories(temp());
      Files.writeString(temp().resolve("blocker"), "x");
      CompoundTag root = TestData.tag(1, "a");
      DataBackups.writeAsync(NAME, root);
      DataBackups.flush();
      assertFalse(Files.exists(main()));
      Files.delete(temp().resolve("blocker"));
      Files.delete(temp());
      DataBackups.init(tempDir);
      DataBackups.writeAsync(NAME, root);
      DataBackups.flush();
      assertEquals(root, NbtFiles.read(main()));
   }
}
