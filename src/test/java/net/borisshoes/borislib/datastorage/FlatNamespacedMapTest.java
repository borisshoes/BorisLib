package net.borisshoes.borislib.datastorage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FlatNamespacedMapTest {

   @BeforeAll
   static void bootstrap(){
      TestServer.bootstrap();
   }

   @Test
   void encodesModThenKeyThenData(){
      Map<String, Map<String, CompoundTag>> map = Map.of(
            "mod_a", Map.of("stats", TestData.tag(1, "a"), "other", TestData.tag(2, "b")),
            "mod_b", Map.of("stats", TestData.tag(3, "c")));
      Tag encoded = FlatNamespacedMap.CODEC.encodeStart(NbtOps.INSTANCE, map).getOrThrow();
      CompoundTag expected = NbtFiles.root("mod_a", "stats", TestData.tag(1, "a"));
      NbtFiles.with(expected, "mod_a", "other", TestData.tag(2, "b"));
      NbtFiles.with(expected, "mod_b", "stats", TestData.tag(3, "c"));
      assertEquals(expected, encoded);
   }

   @Test
   void roundTripsArbitraryNbt(){
      CompoundTag data = TestData.tag(5, "nested");
      data.put("child", TestData.tag(6, "deeper"));
      CompoundTag root = NbtFiles.root("mod", "key", data);
      NbtFiles.with(root, "mod", "empty", new CompoundTag());
      Map<String, Map<String, CompoundTag>> decoded = FlatNamespacedMap.CODEC.parse(NbtOps.INSTANCE, root).getOrThrow();
      assertEquals(data, decoded.get("mod").get("key"));
      assertEquals(new CompoundTag(), decoded.get("mod").get("empty"));
      assertEquals(root, FlatNamespacedMap.CODEC.encodeStart(NbtOps.INSTANCE, decoded).getOrThrow());
   }

   @Test
   void nbtCodecRejectsNonCompoundValues(){
      assertTrue(FlatNamespacedMap.NBT.parse(NbtOps.INSTANCE, IntTag.valueOf(3)).isError());
      CompoundTag root = new CompoundTag();
      CompoundTag modTag = new CompoundTag();
      modTag.putInt("key", 3);
      root.put("mod", modTag);
      assertTrue(FlatNamespacedMap.CODEC.parse(NbtOps.INSTANCE, root).isError());
   }
}
