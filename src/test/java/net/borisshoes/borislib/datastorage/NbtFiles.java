package net.borisshoes.borislib.datastorage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Reads and writes gzip NBT files the same way PlayerObjectStore and DataBackups do. */
final class NbtFiles {
   private NbtFiles(){
   }

   static CompoundTag read(Path path) throws IOException{
      try(DataInputStream in = new DataInputStream(new GZIPInputStream(Files.newInputStream(path)))){
         return NbtIo.read(in);
      }
   }

   static void write(Path path, CompoundTag tag) throws IOException{
      Files.createDirectories(path.getParent());
      try(OutputStream os = Files.newOutputStream(path); GZIPOutputStream gz = new GZIPOutputStream(os); DataOutputStream out = new DataOutputStream(gz)){
         NbtIo.writeUnnamedTagWithFallback(tag, out);
      }
   }

   /** @return a namespaced root holding one {@code mod -> key -> data} entry */
   static CompoundTag root(String modId, String key, CompoundTag data){
      CompoundTag root = new CompoundTag();
      return with(root, modId, key, data);
   }

   /** Adds a {@code mod -> key -> data} entry to a namespaced root. */
   static CompoundTag with(CompoundTag root, String modId, String key, CompoundTag data){
      CompoundTag modTag = root.getCompoundOrEmpty(modId);
      if(modTag.isEmpty()){
         modTag = new CompoundTag();
         root.put(modId, modTag);
      }
      modTag.put(key, data);
      return root;
   }
}
