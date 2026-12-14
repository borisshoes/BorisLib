package net.borisshoes.borislib.datastorage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.ValueInput;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StorableDataTest {

   @Test
   void dirtyHooksDefaultToNoOps(){
      StorableData data = new StorableData() {
         @Override
         public void read(ValueInput view){
         }

         @Override
         public void writeNbt(CompoundTag tag){
         }
      };
      int[] calls = {0};
      // The default setDirtyCallback ignores the callback, so markDirty never reaches it
      assertDoesNotThrow(() -> data.setDirtyCallback(() -> calls[0]++));
      assertDoesNotThrow(data::markDirty);
      assertEquals(0, calls[0]);
   }

   @Test
   void overriddenHooksPropagateDirtiness(){
      TestData data = new TestData();
      int[] calls = {0};
      data.setDirtyCallback(() -> calls[0]++);
      data.markDirty();
      data.markDirty();
      assertEquals(2, calls[0]);
   }
}
