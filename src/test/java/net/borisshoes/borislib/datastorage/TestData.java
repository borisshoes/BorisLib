package net.borisshoes.borislib.datastorage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.ValueInput;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Minimal {@link StorableData} for storage tests. Reading a tag that holds {@code poison: true} throws, as a broken
 * mod's {@code read} would; {@link #throwOnWrite} does the same for {@code writeNbt}.
 */
final class TestData implements StorableData {
   private static final AtomicInteger IDS = new AtomicInteger();

   int value;
   String name = "";
   boolean throwOnWrite;
   boolean writeNothing;
   // Put into the written tag without copying, like a mod that keeps and later mutates a tag it wrote
   CompoundTag kept;
   int dirtyCalls;
   private Runnable dirtyCallback = () -> {
   };

   TestData(){
   }

   TestData(int value, String name){
      this.value = value;
      this.name = name;
   }

   /** @return an identifier no other test uses, so keys never collide in the static {@link DataRegistry} */
   static Identifier uniqueId(String prefix){
      return Identifier.fromNamespaceAndPath("borislib_test", prefix + "_" + IDS.incrementAndGet());
   }

   /** @return the tag {@link #writeNbt} produces for these values */
   static CompoundTag tag(int value, String name){
      CompoundTag tag = new CompoundTag();
      tag.putInt("value", value);
      tag.putString("name", name);
      return tag;
   }

   /** @return a tag that makes {@link #read} throw */
   static CompoundTag poisoned(int value){
      CompoundTag tag = tag(value, "poisoned");
      tag.putBoolean("poison", true);
      return tag;
   }

   @Override
   public void read(ValueInput view){
      if(view.getBooleanOr("poison", false)) throw new IllegalStateException("poisoned test data");
      value = view.getIntOr("value", 0);
      name = view.getStringOr("name", "");
   }

   @Override
   public void writeNbt(CompoundTag tag){
      if(throwOnWrite) throw new IllegalStateException("test encode failure");
      if(writeNothing) return;
      tag.putInt("value", value);
      tag.putString("name", name);
      if(kept != null) tag.put("kept", kept);
   }

   @Override
   public void setDirtyCallback(Runnable callback){
      this.dirtyCallback = callback;
   }

   @Override
   public void markDirty(){
      dirtyCalls++;
      dirtyCallback.run();
   }
}
