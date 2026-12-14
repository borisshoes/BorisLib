package net.borisshoes.borislib.datastorage;

import com.mojang.logging.LogUtils;
import net.borisshoes.borislib.BorisLib;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.ValueInput;
import org.jetbrains.annotations.Nullable;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import static net.borisshoes.borislib.BorisLib.MOD_ID;

/**
 * On-disk cache for every PLAYER-scoped {@link StorableData} object for every player known to the server.
 *
 * <p>File layout: each player has one file at {@code <worldRoot>/players/<modid>/<uuid>.dat}, gzip-compressed
 * NBT, with a {@code .dat_old} backup that is rotated on every successful save. File contents follow the
 * same flat namespaced layout as {@link GlobalState} / {@link WorldState}: {@code mod id → key → encoded
 * NBT}.</p>
 *
 * <p>Two parallel maps per player are cached in memory:</p>
 * <ul>
 *    <li>{@code objects} — decoded live {@link StorableData} instances (mod id → key → object).</li>
 *    <li>{@code raw} — encoded NBT for keys that have not yet been touched in this session. Reads are
 *        lazy: a key moves from {@code raw} to {@code objects} the first time {@link #getLive} is called
 *        for it.</li>
 * </ul>
 *
 * <p>On save, live objects are re-encoded via {@link StorableData#writeNbt(CompoundTag)} and any raw
 * entries that were never accessed are copied through unchanged, so data belonging to other mods (or to
 * mods that aren't currently loaded) is preserved.</p>
 *
 * <p>If the main file is corrupted on read, the store transparently falls back to the {@code .dat_old}
 * backup; if a specific key is unreadable, it attempts a per-key recovery from the backup before falling
 * back to the {@link DataKey}'s default factory.</p>
 *
 * <p>End users should not interact with this class directly — use {@link DataAccess}.</p>
 */
public final class PlayerObjectStore {
   private final Path dir;
   private final Map<UUID, Entry> cache = new ConcurrentHashMap<>();
   
   private static final class Entry {
      final Map<String, Map<String, Object>> objects = new ConcurrentHashMap<>();
      final Map<String, Map<String, CompoundTag>> raw = new ConcurrentHashMap<>();
      // Root tag of the last file read or written, used as the fallback for a key that fails to encode
      volatile CompoundTag lastSaved = null;
      // Root recovered from .dat_old because the main file was unreadable: the encode fallback until the first write
      volatile CompoundTag recovered = null;
      // The main file exists but could not be read, so the next write must not rotate it over the good .dat_old
      volatile boolean mainUnreadable = false;
      // Backup raw data loaded lazily for recovery purposes
      Map<String, Map<String, CompoundTag>> backupRaw = null;
      boolean backupLoaded = false;
   }
   
   /**
    * Opens (creating if necessary) the player-data directory under {@code worldRoot/players/<modid>/} and
    * migrates files from the older {@code worldRoot/data/<modid>/players/} layout if present.
    *
    * @param worldRoot the world's root directory (as returned by
    *                  {@link net.minecraft.server.MinecraftServer#getWorldPath
    *                  MinecraftServer.getWorldPath(LevelResource.ROOT)})
    */
   public PlayerObjectStore(Path worldRoot){
      this.dir = worldRoot.resolve("players").resolve(MOD_ID);
      try{
         Files.createDirectories(dir);
      }catch(Exception ignored){
      
      }
      
      // Migrate from old path (world/data/borislib/players/) to new path (world/players/borislib/)
      Path oldDir = worldRoot.resolve("data").resolve(MOD_ID).resolve("players");
      if(Files.isDirectory(oldDir)){
         try(var stream = Files.list(oldDir)){
            stream.filter(p -> p.toString().endsWith(".dat") || p.toString().endsWith(".dat_old"))
                  .forEach(oldFile -> {
                     Path newFile = dir.resolve(oldFile.getFileName());
                     if(!Files.exists(newFile)){
                        try{
                           Files.move(oldFile, newFile, StandardCopyOption.REPLACE_EXISTING);
                           BorisLib.LOGGER.info("Migrated player data file: {} -> {}", oldFile, newFile);
                        }catch(Exception e){
                           BorisLib.LOGGER.error("Failed to migrate player data file: {} -> {}: {}", oldFile, newFile, e.getMessage());
                           try{
                              Files.copy(oldFile, newFile);
                              BorisLib.LOGGER.info("Copied player data file as fallback: {} -> {}", oldFile, newFile);
                           }catch(Exception e2){
                              BorisLib.LOGGER.error("Failed to copy player data file: {}", e2.getMessage());
                           }
                        }
                     }
                  });
            
            // Try to clean up old directory structure if empty
            try{
               Path dataBorislib = worldRoot.resolve("data").resolve(MOD_ID);
               deleteIfEmptyRecursive(oldDir);
               deleteIfEmptyRecursive(dataBorislib);
            }catch(Exception ignored2){
            }
         }catch(Exception e){
            BorisLib.LOGGER.error("Failed to list old player data directory for migration: {}", e.getMessage());
         }
      }
   }
   
   private static void deleteIfEmptyRecursive(Path dir){
      try{
         if(Files.isDirectory(dir)){
            try(var entries = Files.list(dir)){
               if(entries.findAny().isEmpty()){
                  Files.delete(dir);
               }
            }
         }
      }catch(Exception ignored){
      }
   }
   
   private Path file(UUID u){
      return dir.resolve(u.toString() + ".dat");
   }
   
   private Path backupFile(UUID u){
      return dir.resolve(u.toString() + ".dat_old");
   }
   
   /**
    * Attempts to read NBT from the main file, falling back to backup if corrupted.
    * Returns null if both files are missing or corrupted.
    */
   @Nullable
   private CompoundTag readWithBackup(UUID u){
      Path main = file(u);
      Path backup = backupFile(u);
      
      // Try main file first
      if(Files.exists(main)){
         try(DataInputStream in = new DataInputStream(new GZIPInputStream(Files.newInputStream(main)))){
            return NbtIo.read(in);
         }catch(Exception e){
            BorisLib.LOGGER.warn("Failed to read player data file {}, trying backup: {}", main, e.getMessage());
         }
      }
      
      // Fall back to backup
      if(Files.exists(backup)){
         try(DataInputStream in = new DataInputStream(new GZIPInputStream(Files.newInputStream(backup)))){
            BorisLib.LOGGER.info("Successfully loaded player data from backup file for {}", u);
            return NbtIo.read(in);
         }catch(Exception e){
            BorisLib.LOGGER.error("Failed to read backup player data file {} as well: {}", backup, e.getMessage());
         }
      }
      
      return null;
   }
   
   /** Reads only the main file, returning null (quietly) if it is missing or unreadable. */
   @Nullable
   private CompoundTag readMainOnly(UUID u){
      Path main = file(u);
      if(!Files.exists(main)) return null;
      try(DataInputStream in = new DataInputStream(new GZIPInputStream(Files.newInputStream(main)))){
         return NbtIo.read(in);
      }catch(Exception e){
         return null;
      }
   }

   /**
    * Reads only the backup file NBT without affecting the main data.
    * Returns null if backup doesn't exist or is corrupted.
    */
   @Nullable
   private CompoundTag readBackupOnly(UUID u){
      Path backup = backupFile(u);
      if(!Files.exists(backup)) return null;
      try(DataInputStream in = new DataInputStream(new GZIPInputStream(Files.newInputStream(backup)))){
         return NbtIo.read(in);
      }catch(Exception e){
         BorisLib.LOGGER.warn("Failed to read backup file for recovery: {}", e.getMessage());
         return null;
      }
   }
   
   /**
    * Lazily loads and parses the backup file's raw data for recovery purposes.
    */
   private void ensureBackupLoaded(UUID u, Entry e){
      if(e.backupLoaded) return;
      e.backupLoaded = true;
      
      CompoundTag backupRoot = readBackupOnly(u);
      if(backupRoot == null) return;
      
      try{
         Map<String, Map<String, CompoundTag>> decoded = parseNamespacedMap(backupRoot);
         if(decoded != null){
            e.backupRaw = new HashMap<>();
            decoded.forEach((modId, inner) -> e.backupRaw.put(modId, new HashMap<>(inner)));
         }
      }catch(Exception ex){
         BorisLib.LOGGER.warn("Failed to parse backup data structure for recovery: {}", ex.getMessage());
      }
   }
   
   /**
    * Parses a CompoundTag as a nested map of {modId -> {key -> CompoundTag}}.
    */
   private Map<String, Map<String, CompoundTag>> parseNamespacedMap(CompoundTag root){
      Map<String, Map<String, CompoundTag>> result = new HashMap<>();
      for(String modId : root.keySet()){
         if(root.get(modId) instanceof CompoundTag modTag){
            Map<String, CompoundTag> inner = new HashMap<>();
            for(String key : modTag.keySet()){
               if(modTag.get(key) instanceof CompoundTag keyTag){
                  inner.put(key, keyTag);
               }
            }
            result.put(modId, inner);
         }
      }
      return result;
   }
   
   /**
    * Attempts to recover a key's data from the backup file.
    * Returns null if backup doesn't have valid data for this key.
    */
   @Nullable
   private <T extends StorableData> T tryRecoverFromBackup(UUID u, Entry e, DataKey<T> key){
      ensureBackupLoaded(u, e);
      if(e.backupRaw == null) return null;
      
      Map<String, CompoundTag> modRaw = e.backupRaw.get(key.modId());
      if(modRaw == null) return null;
      
      CompoundTag backupTag = modRaw.get(key.key());
      if(backupTag == null) return null;
      
      T recovered = decode(key, backupTag, u, key.id().toString() + " (from backup)");
      if(recovered != null){
         BorisLib.LOGGER.info("Successfully recovered data for key {} player {} from backup", key.id(), u);
      }
      return recovered;
   }
   
   private Entry getEntry(UUID u){
      return cache.computeIfAbsent(u, id -> {
         Entry e = new Entry();
         CompoundTag root = readMainOnly(id);
         // Data recovered from the backup leaves lastSaved null, so the first save rewrites the broken main file
         if(root != null){
            e.lastSaved = root;
         }else{
            e.mainUnreadable = Files.exists(file(id));
            root = readWithBackup(id);
            e.recovered = root;
         }
         if(root == null) return e;
         try{
            Map<String, Map<String, CompoundTag>> decoded = parseNamespacedMap(root);
            if(decoded != null){
               // Deep-copy into mutable maps
               decoded.forEach((modId, inner) -> {
                  Map<String, CompoundTag> mutableInner = new ConcurrentHashMap<>(inner);
                  e.raw.put(modId, mutableInner);
               });
            }
         }catch(Exception ex){
            BorisLib.LOGGER.error("Failed to parse player data structure for {}: {}", id, ex.getMessage());
         }
         return e;
      });
   }
   
   @SuppressWarnings("unchecked")
   public <T extends StorableData> T getLive(UUID u, DataKey<T> key){
      Entry e = getEntry(u);
      Map<String, Object> modObjs = e.objects.computeIfAbsent(key.modId(), k -> new ConcurrentHashMap<>());
      
      // computeIfAbsent is atomic on ConcurrentHashMap — only one thread runs the
      // mapping function for a given key, preventing the race where two threads both
      // see null, one grabs the raw NBT, and the other overwrites with a blank default.
      return (T) modObjs.computeIfAbsent(key.key(), k -> decodeOrCreate(u, e, key));
   }
   
   private <T extends StorableData> Object decodeOrCreate(UUID u, Entry e, DataKey<T> key){
      // Try lazy-decode from raw NBT
      Map<String, CompoundTag> modRaw = e.raw.get(key.modId());
      if(modRaw != null){
         CompoundTag n = modRaw.remove(key.key());
         if(n != null){
            T decoded = decode(key, n, u, key.id().toString());
            if(decoded != null){
               if(modRaw.isEmpty()) e.raw.remove(key.modId());
               return decoded;
            }
            // decode returned null (corrupted data). Stash the stored bytes before anything replaces them, then try
            // to recover from backup
            BorisLib.LOGGER.warn("Corrupted data for key {} player {}, attempting recovery from backup", key.id(), u);
            stashUndecodable(modRaw, key, n, "player " + u);
            
            T recovered = tryRecoverFromBackup(u, e, key);
            if(recovered != null) return recovered;
            BorisLib.LOGGER.warn("Could not recover key {} for player {} from backup, using default value", key.id(), u);
         }
      }
      
      // Create default
      T created = key.makeDefaultPlayer(u);
      if(created == null){
         BorisLib.LOGGER.warn("DataKey<{}> default factory returned null for player {}. This may cause issues.", key.id(), u);
         throw new IllegalStateException("DataKey<" + key.id() + "> default factory returned null for player " + u);
      }
      return created;
   }
   
   public <T extends StorableData> void setLive(UUID u, DataKey<T> key, T value){
      Entry e = getEntry(u);
      T toStore = value != null ? value : key.makeDefaultPlayer(u);
      if(toStore == null){
         BorisLib.LOGGER.error("Cannot store null value for key {} player {} and default factory also returned null", key.id(), u);
         return;
      }
      e.objects.computeIfAbsent(key.modId(), k -> new ConcurrentHashMap<>()).put(key.key(), toStore);
      Map<String, CompoundTag> modRaw = e.raw.get(key.modId());
      if(modRaw != null){
         modRaw.remove(key.key());
         if(modRaw.isEmpty()) e.raw.remove(key.modId());
      }
   }
   
   /**
    * @param u   the player's UUID
    * @param key the registered player key
    * @return {@code true} if the player has a live value or stored NBT for the key; never creates a default
    */
   public boolean has(UUID u, DataKey<?> key){
      Entry e = getEntry(u);
      Map<String, Object> modObjs = e.objects.get(key.modId());
      if(modObjs != null && modObjs.containsKey(key.key())) return true;
      Map<String, CompoundTag> modRaw = e.raw.get(key.modId());
      return modRaw != null && modRaw.containsKey(key.key());
   }

   /**
    * Reads one key without adding the player to the cache. Cached players return their live value; for anyone
    * else the file is read and the value decoded into a detached object, so changes to it are not saved.
    * Used by {@link DataAccess#snapshotAllPlayerData}.
    *
    * @param u   the player's UUID
    * @param key the registered player key
    * @param <T> the data type
    * @return the value, or a fresh default if the player has none stored
    */
   public <T extends StorableData> T peek(UUID u, DataKey<T> key){
      if(cache.containsKey(u)) return getLive(u, key);
      CompoundTag root = readWithBackup(u);
      if(root != null){
         CompoundTag tag = root.getCompoundOrEmpty(key.modId()).getCompoundOrEmpty(key.key());
         if(!tag.isEmpty()){
            T decoded = decode(key, tag, u, key.id().toString());
            if(decoded != null) return decoded;
         }
      }
      return key.makeDefaultPlayer(u);
   }

   /**
    * Ensures the player's data file is loaded and its raw NBT parsed. Called by
    * {@link DataAccess#onPlayerJoin(ServerPlayer)} so subsequent {@link #getLive} calls during the same
    * tick are guaranteed not to hit disk.
    *
    * @param u the player's UUID
    */
   public void preload(UUID u){
      /* touch the entry so raw NBT (if any) is parsed once */
      getEntry(u);
   }
   
   /**
    * Writes the player's cached data back to disk atomically (write-temp + rotate-backup + rename) so a
    * crash mid-write cannot corrupt the {@code .dat} file.
    *
    * <p>Both live objects (encoded via {@link StorableData#writeNbt}) and never-decoded raw entries are
    * persisted.</p>
    *
    * @param u the player's UUID
    */
   public void save(UUID u){
      Entry e = cache.get(u);
      if(e == null){
         BorisLib.LOGGER.debug("No cache entry for player {} during save, skipping", u);
         return;
      }
      
      // Build a namespaced NBT map by encoding live objects + copying remaining raw
      CompoundTag out = new CompoundTag();
      
      // 1) encode objects using StorableData.write()
      for(var modEntry : e.objects.entrySet()){
         String modId = modEntry.getKey();
         try{
            CompoundTag modTag = out.getCompoundOrEmpty(modId);
            if(modTag.isEmpty()){
               modTag = new CompoundTag();
               out.put(modId, modTag);
            }
            for(var kv : modEntry.getValue().entrySet()){
               String key = kv.getKey();
               Object value = kv.getValue();
               try{
                  if(value instanceof StorableData storable){
                     CompoundTag encoded = encode(storable, modId + ":" + key);
                     if(encoded == null){
                        // The encoder threw. Keep the last saved bytes rather than dropping the key from the file.
                        CompoundTag prev = previousFor(e, modId, key);
                        if(prev != null){
                           modTag.put(key, prev);
                           BorisLib.LOGGER.warn("Encode for key {}:{} player {} failed - kept last saved value", modId, key, u);
                        }
                        continue;
                     }
                     // Validate: skip empty compounds to avoid saving uninitialized data
                     if(encoded.isEmpty()){
                        BorisLib.LOGGER.warn("Skipping save for key {}:{} player {} - encoded data is empty/invalid", modId, key, u);
                        continue;
                     }
                     modTag.put(key, encoded);
                  }
               }catch(Exception ex){
                  BorisLib.LOGGER.error("Failed to encode key {}:{} for player {}: {}", modId, key, u, ex.getMessage());
                  CompoundTag prev = previousFor(e, modId, key);
                  if(prev != null) modTag.put(key, prev);
               }
            }
         }catch(Exception ex){
            BorisLib.LOGGER.error("Failed to save data for mod {} player {}: {}", modId, u, ex.getMessage());
         }
      }
      
      // 2) copy any raw entries we never decoded
      for(var modEntry : e.raw.entrySet()){
         String modId = modEntry.getKey();
         try{
            CompoundTag modTag = out.getCompoundOrEmpty(modId);
            if(modTag.isEmpty()){
               modTag = new CompoundTag();
               out.put(modId, modTag);
            }
            for(var kv : modEntry.getValue().entrySet()){
               if(!modTag.contains(kv.getKey())){
                  modTag.put(kv.getKey(), kv.getValue());
               }
            }
         }catch(Exception ex){
            BorisLib.LOGGER.error("Failed to copy raw data for mod {} player {}: {}", modId, u, ex.getMessage());
         }
      }
      
      // Nothing changed since the last read or write: skip the write so .dat_old stays a genuinely older copy
      if(out.equals(e.lastSaved)){
         BorisLib.LOGGER.debug("Player data for {} unchanged, skipping write", u);
         return;
      }
      writeFile(u, e, out);
   }

   /**
    * Writes only one key's current value to disk; every other key is written exactly as it was in the last file read
    * or written, so other mods' on-disk data stays in step with vanilla's last save. The player stays dirty, so the
    * next normal save writes everything. Does a full {@link #save} instead when there is no such file to build on
    * (no file yet, or the main file was unreadable and data came from the backup), since a partial file would
    * otherwise replace the only good copy.
    *
    * @param u   the player's UUID
    * @param key the registered player key to write
    */
   public void saveKey(UUID u, DataKey<?> key){
      Entry e = cache.get(u);
      if(e == null){
         BorisLib.LOGGER.debug("No cache entry for player {} during key save, skipping", u);
         return;
      }
      CompoundTag last = e.lastSaved;
      if(last == null){
         save(u);
         return;
      }
      Map<String, Object> modObjs = e.objects.get(key.modId());
      // Not decoded this session, so what is on disk is already current
      if(modObjs == null || !(modObjs.get(key.key()) instanceof StorableData storable)) return;
      CompoundTag encoded = encode(storable, key.id().toString());
      if(encoded == null || encoded.isEmpty()){
         BorisLib.LOGGER.warn("Skipping immediate save for key {} player {} - encoded data is empty/invalid", key.id(), u);
         return;
      }
      CompoundTag out = last.copy();
      CompoundTag modTag = out.getCompoundOrEmpty(key.modId());
      if(modTag.isEmpty()){
         modTag = new CompoundTag();
         out.put(key.modId(), modTag);
      }
      modTag.put(key.key(), encoded);
      // A stash made this session is not in the last file yet, and would otherwise only survive in .dat_old
      String stashKey = key.key() + DataKey.UNDECODABLE_SUFFIX;
      Map<String, CompoundTag> modRaw = e.raw.get(key.modId());
      if(modRaw != null && !modTag.contains(stashKey) && modRaw.get(stashKey) instanceof CompoundTag stash){
         modTag.put(stashKey, stash);
      }
      if(out.equals(last)) return;
      writeFile(u, e, out);
   }

   /** Atomically writes {@code out} as the player's file and records it as the last saved copy. */
   private void writeFile(UUID u, Entry e, CompoundTag out){
      // Write file with backup rotation:
      // 1. Write to temp file
      // 2. Move existing main -> backup (if main exists)
      // 3. Move temp -> main
      Path main = file(u);
      Path backup = backupFile(u);
      Path temp = dir.resolve(u + ".dat_tmp");
      
      try{
         // Write to temp file first
         try(OutputStream os = Files.newOutputStream(temp); GZIPOutputStream gz = new GZIPOutputStream(os); DataOutputStream outStr = new DataOutputStream(gz)){
            NbtIo.writeUnnamedTagWithFallback(out, outStr);
         }
         
         // Rotate: main -> backup (only if main exists and is valid)
         if(Files.exists(main)){
            if(e.mainUnreadable){
               // Rotating would replace the good .dat_old the data was recovered from with the broken file, so the
               // broken file is set aside for inspection instead
               try{
                  Files.move(main, dir.resolve(u + ".dat_corrupt"), StandardCopyOption.REPLACE_EXISTING);
               }catch(Exception ex){
                  BorisLib.LOGGER.warn("Failed to set aside unreadable data file for player {}: {}", u, ex.getMessage());
               }
            }else{
               try{
                  Files.move(main, backup, StandardCopyOption.REPLACE_EXISTING);
               }catch(Exception ex){
                  BorisLib.LOGGER.warn("Failed to create backup for player {}, continuing anyway: {}", u, ex.getMessage());
               }
            }
         }
         
         // Move temp -> main
         Files.move(temp, main, StandardCopyOption.REPLACE_EXISTING);
         // Copied: out holds tags that mods' writeNbt may keep and mutate later, which would make a changed save
         // compare equal and be skipped
         e.lastSaved = out.copy();
         e.recovered = null;
         e.mainUnreadable = false;
         BorisLib.LOGGER.debug("Successfully saved player data for {}", u);
      }catch(Exception ex){
         BorisLib.LOGGER.error("Failed to save player data for {}: {}", u, ex.getMessage());
         // Clean up temp file if it exists
         try{
            Files.deleteIfExists(temp);
         }catch(Exception ignored){
         }
      }
   }
   
   /** Last-persisted NBT for a key, from the last file this store read or wrote (or recovered) for the player. */
   @Nullable
   private static CompoundTag previousFor(Entry e, String modId, String key){
      CompoundTag last = e.lastSaved != null ? e.lastSaved : e.recovered;
      if(last == null) return null;
      CompoundTag prevKey = last.getCompoundOrEmpty(modId).getCompoundOrEmpty(key);
      return prevKey.isEmpty() ? null : prevKey;
   }

   /**
    * Keeps stored NBT that failed to decode under {@code <key>$undecodable} in the same mod's raw map. '$' can never
    * appear in an {@link net.minecraft.resources.Identifier} path, so no {@link DataKey} claims it: it is passed
    * through untouched on every save while the key itself carries on with its default value as before. Only the
    * first failure is kept, so a later failure of the replacement data cannot overwrite the original.
    *
    * <p>Shared by {@link GlobalState} and {@link WorldState}.</p>
    */
   static void stashUndecodable(Map<String, CompoundTag> modRaw, DataKey<?> key, CompoundTag tag, String where){
      String stashKey = key.key() + DataKey.UNDECODABLE_SUFFIX;
      if(modRaw.putIfAbsent(stashKey, tag) == null){
         BorisLib.LOGGER.error("Data for key {} ({}) could not be decoded; the original is kept on disk as {}:{} for recovery", key.id(), where, key.modId(), stashKey);
      }else{
         BorisLib.LOGGER.error("Data for key {} ({}) could not be decoded; an earlier undecodable copy is already kept as {}:{}", key.id(), where, key.modId(), stashKey);
      }
   }

   /**
    * @return a deep snapshot of every cached player's mod → key → object map. Used by
    *         {@link DataAccess#onServerStop(MinecraftServer)} to iterate every loaded player exactly once.
    */
   public Map<UUID, Map<String, Map<String, Object>>> snapshotAllObjects(){
      Map<UUID, Map<String, Map<String, Object>>> copy = new HashMap<>();
      cache.forEach((u, e) -> {
         Map<String, Map<String, Object>> m = new HashMap<>();
         e.objects.forEach((mod, inner) -> m.put(mod, Map.copyOf(inner)));
         copy.put(u, Map.copyOf(m));
      });
      return copy;
   }
   
   /**
    * Lists all player UUIDs that have data files on disk, including players whose only readable file is the backup.
    * Used by allPlayerDataFor to discover offline players that aren't in the cache.
    */
   public java.util.Set<UUID> listAllStoredUuids(){
      java.util.Set<UUID> uuids = new java.util.HashSet<>(cache.keySet());
      if(Files.isDirectory(dir)){
         try(var stream = Files.list(dir)){
            stream.forEach(p -> {
               String name = p.getFileName().toString();
               // Strip the ".dat" or ".dat_old" suffix to get the UUID string
               String uuidStr;
               if(name.endsWith(".dat")){
                  uuidStr = name.substring(0, name.length() - 4);
               }else if(name.endsWith(".dat_old")){
                  uuidStr = name.substring(0, name.length() - 8);
               }else{
                  return;
               }
               try{
                  uuids.add(UUID.fromString(uuidStr));
               }catch(IllegalArgumentException ignored){
                  // Not a valid UUID filename, skip
               }
            });
         }catch(Exception e){
            BorisLib.LOGGER.warn("Failed to list player data directory: {}", e.getMessage());
         }
      }
      return uuids;
   }
   
   /**
    * Safely encodes a StorableData object to NBT.
    * Returns null if encoding fails, with a warning logged.
    */
   @Nullable
   private static CompoundTag encode(StorableData data, String keyId){
      if(data == null){
         BorisLib.LOGGER.warn("Cannot encode null value for key {}", keyId);
         return null;
      }
      try{
         CompoundTag tag = new CompoundTag();
         data.writeNbt(tag);
         return tag;
      }catch(Exception e){
         BorisLib.LOGGER.warn("Failed to encode data for key {}: {}", keyId, e.getMessage());
         return null;
      }
   }
   
   /**
    * Safely decodes NBT into a StorableData object using ValueInput.
    * Creates a default instance and populates it field-by-field for partial decode resilience.
    * Returns null only if the default factory fails.
    */
   @Nullable
   private static <T extends StorableData> T decode(DataKey<T> key, CompoundTag tag, UUID playerUuid, String keyId){
      try{
         // Create a fresh default instance
         T instance = key.makeDefaultPlayer(playerUuid);
         if(instance == null){
            BorisLib.LOGGER.error("DataKey<{}> default factory returned null during decode for player {}", keyId, playerUuid);
            return null;
         }
         
         if(BorisLib.SERVER == null){
            BorisLib.LOGGER.error("Cannot decode player key {} for player {} - server is null", keyId, playerUuid);
            return null;
         }
         
         // Read field-by-field - each field handles its own errors/defaults
         ValueInput view = TagValueInput.create(new ProblemReporter.ScopedCollector(LogUtils.getLogger()), BorisLib.SERVER.registryAccess(), tag);
         instance.read(view);
         return instance;
      }catch(Exception e){
         BorisLib.LOGGER.error("Failed to decode data for key {} player {}: {}", keyId, playerUuid, e.getMessage());
         BorisLib.LOGGER.warn("  NBT contents: {}", tag.isEmpty() ? "(empty)" : tag);
         return null;
      }
   }
}
