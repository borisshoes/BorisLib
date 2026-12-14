package net.borisshoes.borislib.utils;

import com.mojang.serialization.Codec;
import net.borisshoes.borislib.TestBootstrap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.ItemStackWithSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CodecUtilsTest {
   private static RegistryAccess registries;

   @BeforeAll
   static void bootstrap(){
      // Item stacks need their default components bound
      TestBootstrap.init();
      registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
   }

   private static <T> T roundTrip(Codec<T> codec, T value){
      Tag tag = codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow();
      return codec.parse(NbtOps.INSTANCE, tag).getOrThrow();
   }

   private static NonNullList<ItemStack> read(CompoundTag tag, int size){
      NonNullList<ItemStack> stacks = NonNullList.withSize(size, ItemStack.EMPTY);
      CodecUtils.readBigInventory(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag), stacks);
      return stacks;
   }

   private static CompoundTag write(NonNullList<ItemStack> stacks, boolean setIfEmpty){
      TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
      CodecUtils.writeBigInventory(output, stacks, setIfEmpty);
      return output.buildResult();
   }

   @Test
   void blockPosListRoundTrips(){
      List<BlockPos> list = List.of(new BlockPos(1, 2, 3), new BlockPos(-30_000_000, -64, 30_000_000), BlockPos.ZERO);
      assertEquals(list, roundTrip(CodecUtils.BLOCKPOS_LIST, list));
      assertEquals(List.of(), roundTrip(CodecUtils.BLOCKPOS_LIST, List.of()));
   }

   @Test
   void compoundListRoundTrips(){
      CompoundTag a = new CompoundTag();
      a.putInt("x", 5);
      CompoundTag b = new CompoundTag();
      b.putString("name", "value");
      b.put("nested", a.copy());
      List<CompoundTag> list = List.of(a, b, new CompoundTag());
      assertEquals(list, roundTrip(CodecUtils.COMPOUND_LIST, list));
   }

   @Test
   void stringListAndArrayRoundTrip(){
      List<String> list = List.of("a", "", "with space", "unicode ☃");
      assertEquals(list, roundTrip(CodecUtils.STRING_LIST, list));
      String[] array = list.toArray(String[]::new);
      assertArrayEquals(array, roundTrip(CodecUtils.STRING_ARRAY, array));
      assertArrayEquals(new String[0], roundTrip(CodecUtils.STRING_ARRAY, new String[0]));
   }

   @Test
   void stringArrayIsEncodedAsAList(){
      Tag tag = CodecUtils.STRING_ARRAY.encodeStart(NbtOps.INSTANCE, new String[]{"x", "y"}).getOrThrow();
      assertEquals(tag, CodecUtils.STRING_LIST.encodeStart(NbtOps.INSTANCE, List.of("x", "y")).getOrThrow());
   }

   @Test
   void uuidCodecRoundTripsAsString(){
      UUID uuid = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
      Tag tag = CodecUtils.UUID_CODEC.encodeStart(NbtOps.INSTANCE, uuid).getOrThrow();
      assertEquals(StringTag.valueOf("123e4567-e89b-12d3-a456-426614174000"), tag);
      assertEquals(uuid, roundTrip(CodecUtils.UUID_CODEC, uuid));
   }

   @Test
   void uuidCodecRejectsInvalidStrings(){
      var result = assertDoesNotThrow(() -> CodecUtils.UUID_CODEC.parse(NbtOps.INSTANCE, StringTag.valueOf("not-a-uuid")));
      assertTrue(result.isError());
      assertTrue(CodecUtils.UUID_CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).isError());
   }

   @Test
   void aabbCodecRoundTrips(){
      AABB box = new AABB(-1.5, 0, 2.25, 10, 64.5, 3);
      assertEquals(box, roundTrip(CodecUtils.AABB_CODEC, box));
      AABB point = new AABB(1, 1, 1, 1, 1, 1);
      assertEquals(point, roundTrip(CodecUtils.AABB_CODEC, point));
   }

   @Test
   void aabbCodecUsesNamedFields(){
      CompoundTag tag = (CompoundTag) CodecUtils.AABB_CODEC.encodeStart(NbtOps.INSTANCE, new AABB(1, 2, 3, 4, 5, 6)).getOrThrow();
      assertEquals(1.0, tag.getDoubleOr("minX", -1));
      assertEquals(2.0, tag.getDoubleOr("minY", -1));
      assertEquals(3.0, tag.getDoubleOr("minZ", -1));
      assertEquals(4.0, tag.getDoubleOr("maxX", -1));
      assertEquals(5.0, tag.getDoubleOr("maxY", -1));
      assertEquals(6.0, tag.getDoubleOr("maxZ", -1));
      tag.remove("maxZ");
      assertTrue(CodecUtils.AABB_CODEC.parse(NbtOps.INSTANCE, tag).isError());
   }

   @Test
   void bigStackCodecKeepsSlotsAboveAByte(){
      ItemStackWithSlot stack = new ItemStackWithSlot(300, new ItemStack(Items.DIAMOND, 7));
      CompoundTag tag = (CompoundTag) CodecUtils.BIG_STACK_CODEC.encodeStart(NbtOps.INSTANCE, stack).getOrThrow();
      assertEquals(300, tag.getIntOr("Slot", -1));
      ItemStackWithSlot decoded = CodecUtils.BIG_STACK_CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
      assertEquals(300, decoded.slot());
      assertTrue(ItemStack.matches(stack.stack(), decoded.stack()));
   }

   @Test
   void bigStackCodecDefaultsMissingSlotToZero(){
      CompoundTag tag = (CompoundTag) CodecUtils.BIG_STACK_CODEC.encodeStart(NbtOps.INSTANCE, new ItemStackWithSlot(4, new ItemStack(Items.STONE))).getOrThrow();
      tag.remove("Slot");
      assertEquals(0, CodecUtils.BIG_STACK_CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow().slot());
   }

   @Test
   void bigInventoryRoundTrips(){
      NonNullList<ItemStack> stacks = NonNullList.withSize(400, ItemStack.EMPTY);
      stacks.set(0, new ItemStack(Items.DIAMOND, 3));
      stacks.set(255, new ItemStack(Items.STONE, 64));
      stacks.set(399, new ItemStack(Items.ENDER_PEARL, 16));
      CompoundTag tag = write(stacks, false);
      assertEquals(3, tag.getListOrEmpty("Items").size());
      NonNullList<ItemStack> read = read(tag, 400);
      for(int i = 0; i < stacks.size(); i++){
         assertTrue(ItemStack.matches(stacks.get(i), read.get(i)), "slot " + i);
      }
   }

   @Test
   void writeBigInventoryDropsEmptyListUnlessAsked(){
      NonNullList<ItemStack> empty = NonNullList.withSize(5, ItemStack.EMPTY);
      assertFalse(write(empty, false).contains("Items"));
      CompoundTag kept = write(empty, true);
      assertTrue(kept.contains("Items"));
      assertTrue(kept.getListOrEmpty("Items").isEmpty());
   }

   @Test
   void readBigInventorySkipsSlotsOutsideTheContainer(){
      NonNullList<ItemStack> stacks = NonNullList.withSize(10, ItemStack.EMPTY);
      stacks.set(2, new ItemStack(Items.APPLE));
      stacks.set(9, new ItemStack(Items.BREAD));
      NonNullList<ItemStack> read = read(write(stacks, false), 5);
      assertTrue(read.get(2).is(Items.APPLE));
      for(int i = 0; i < read.size(); i++){
         if(i != 2) assertTrue(read.get(i).isEmpty());
      }
   }

   @Test
   void readBigInventoryOfMissingListLeavesStacksAlone(){
      NonNullList<ItemStack> stacks = NonNullList.withSize(3, ItemStack.EMPTY);
      stacks.set(1, new ItemStack(Items.APPLE));
      CodecUtils.readBigInventory(TagValueInput.create(ProblemReporter.DISCARDING, registries, new CompoundTag()), stacks);
      assertTrue(stacks.get(1).is(Items.APPLE));
   }

   @Test
   void readBigInventorySkipsUndecodableEntries(){
      NonNullList<ItemStack> stacks = NonNullList.withSize(3, ItemStack.EMPTY);
      stacks.set(0, new ItemStack(Items.APPLE));
      CompoundTag tag = write(stacks, false);
      ListTag items = tag.getListOrEmpty("Items");
      CompoundTag broken = new CompoundTag();
      broken.putInt("Slot", 1);
      broken.putString("id", "minecraft:definitely_not_an_item");
      items.add(broken);
      tag.put("Items", items);
      NonNullList<ItemStack> read = read(tag, 3);
      assertTrue(read.get(0).is(Items.APPLE));
      assertTrue(read.get(1).isEmpty());
   }
}
