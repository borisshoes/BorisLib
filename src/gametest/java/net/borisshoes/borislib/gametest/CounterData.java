package net.borisshoes.borislib.gametest;

import net.borisshoes.borislib.datastorage.StorableData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.ValueInput;

/**
 * Minimal {@link StorableData} for the data tests: one int, plus switches that make reading or writing fail the way a
 * broken mod's data would.
 */
public class CounterData implements StorableData {

   /** Stored data carrying this flag throws on read, like data a mod can no longer decode. */
   public static final String EXPLODE = "explode";

   public int value;
   public boolean failWrite;

   @Override
   public void read(ValueInput view){
      if(view.getBooleanOr(EXPLODE, false)) throw new IllegalStateException("Test data asked to fail decoding");
      value = view.getIntOr("value", 0);
   }

   @Override
   public void writeNbt(CompoundTag tag){
      if(failWrite) throw new IllegalStateException("Test data asked to fail encoding");
      tag.putInt("value", value);
   }
}
