package net.borisshoes.borislib.utils;

import com.mojang.datafixers.util.Either;
import com.mojang.datafixers.util.Pair;
import net.borisshoes.borislib.TestBootstrap;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.ObjectContents;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MinecraftUtilsTest {

   @BeforeAll
   static void bootstrap(){
      // Item stacks need their default components bound, and tag lookups need bound tags
      TestBootstrap.init();
   }

   private static Holder<Enchantment> enchantment(String name){
      Enchantment.EnchantmentDefinition definition = Enchantment.definition(HolderSet.direct(), 1, 5, Enchantment.constantCost(1), Enchantment.constantCost(10), 1, EquipmentSlotGroup.ANY);
      return Holder.direct(Enchantment.enchantment(definition).build(Identifier.fromNamespaceAndPath("test", name)));
   }

   private static ItemContainerContents contents(ItemStack... stacks){
      return ItemContainerContents.fromItems(List.of(stacks));
   }

   private static List<ItemStack> items(ItemContainerContents contents){
      return contents.itemCopies().toList();
   }

   @Test
   void similarBlocksIncludeTheBaseBlock(){
      Set<Block> blocks = MinecraftUtils.getSimilarBlocks(Blocks.STONE);
      assertTrue(blocks.contains(Blocks.STONE));
      for(Block block : blocks){
         assertEquals("stone", block.builtInRegistryHolder().key().identifier().getPath());
      }
   }

   @Test
   void parseItemOrTagParsesItems(){
      Either<Item, TagKey<Item>> diamond = MinecraftUtils.parseItemOrTag("minecraft:diamond");
      assertNotNull(diamond);
      assertEquals(Items.DIAMOND, diamond.left().orElseThrow());
      assertEquals(Items.STONE, MinecraftUtils.parseItemOrTag("stone").left().orElseThrow());
   }

   @Test
   void parseItemOrTagParsesTags(){
      Either<Item, TagKey<Item>> logs = MinecraftUtils.parseItemOrTag("#minecraft:logs");
      assertNotNull(logs);
      assertEquals(TagKey.create(Registries.ITEM, Identifier.withDefaultNamespace("logs")), logs.right().orElseThrow());
      // Tags do not have to exist to be parsed
      assertEquals(Identifier.fromNamespaceAndPath("mymod", "anything"), MinecraftUtils.parseItemOrTag("#mymod:anything").right().orElseThrow().location());
   }

   @Test
   void parseItemOrTagOfUnknownItemIsNull(){
      assertNull(MinecraftUtils.parseItemOrTag("minecraft:not_a_real_item"));
      assertNull(MinecraftUtils.parseItemOrTag("mymod:diamond"));
   }

   @Test
   void atlasedItemTextureUsesTheItemAtlas(){
      MutableComponent text = MinecraftUtils.getAtlasedTexture(Items.DIAMOND);
      ObjectContents contents = assertInstanceOf(ObjectContents.class, text.getContents());
      assertEquals(new AtlasSprite(AtlasIds.ITEMS, Identifier.withDefaultNamespace("item/diamond")), contents.contents());
   }

   @Test
   void atlasedBlockTextureUsesTheBlockAtlas(){
      MutableComponent text = MinecraftUtils.getAtlasedTexture(Blocks.OAK_PLANKS);
      ObjectContents contents = assertInstanceOf(ObjectContents.class, text.getContents());
      assertEquals(new AtlasSprite(AtlasIds.BLOCKS, Identifier.withDefaultNamespace("block/oak_planks")), contents.contents());
   }

   @Test
   void atlasedCustomTexture(){
      Identifier atlas = Identifier.fromNamespaceAndPath("mymod", "gui");
      Identifier sprite = Identifier.fromNamespaceAndPath("mymod", "icon/star");
      ObjectContents contents = assertInstanceOf(ObjectContents.class, MinecraftUtils.getAtlasedTexture(atlas, sprite).getContents());
      assertEquals(new AtlasSprite(atlas, sprite), contents.contents());
   }

   @Test
   void closestAndLargestOfEmptyListsAreNull(){
      assertNull(MinecraftUtils.getClosestEntity(new ArrayList<>(), Vec3.ZERO));
      assertNull(MinecraftUtils.getLargestItemEntity(new ArrayList<>()));
   }

   @Test
   void removeLoreReturnsACopyWithoutLore(){
      ItemStack stack = new ItemStack(Items.DIAMOND, 3);
      stack.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("line"))));
      ItemStack result = MinecraftUtils.removeLore(stack);
      assertNotSame(stack, result);
      assertTrue(result.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines().isEmpty());
      assertTrue(ItemStack.isSameItemSameComponents(new ItemStack(Items.DIAMOND), result));
      assertEquals(3, result.getCount());
      assertTrue(result.is(Items.DIAMOND));
      assertTrue(stack.has(DataComponents.LORE));
   }

   @Test
   void removeLoreOfPlainStackIsACopy(){
      ItemStack stack = new ItemStack(Items.STONE, 5);
      ItemStack result = MinecraftUtils.removeLore(stack);
      assertNotSame(stack, result);
      assertTrue(result.is(Items.STONE));
      assertEquals(5, result.getCount());
      // Back to the default empty lore rather than removed, so it still stacks with a plain stack
      assertTrue(ItemStack.isSameItemSameComponents(stack, result));
   }

   @Test
   void enchantComponentOfNothingIsEmpty(){
      assertTrue(MinecraftUtils.makeEnchantComponent().isEmpty());
   }

   @Test
   void enchantComponentKeepsEveryEnchantment(){
      Holder<Enchantment> sharp = enchantment("sharp");
      Holder<Enchantment> swift = enchantment("swift");
      ItemEnchantments enchants = MinecraftUtils.makeEnchantComponent(new EnchantmentInstance(sharp, 3), new EnchantmentInstance(swift, 1));
      assertEquals(2, enchants.size());
      assertEquals(3, enchants.getLevel(sharp));
      assertEquals(1, enchants.getLevel(swift));
   }

   @Test
   void enchantComponentKeepsTheHighestLevel(){
      Holder<Enchantment> sharp = enchantment("sharp");
      assertEquals(5, MinecraftUtils.makeEnchantComponent(new EnchantmentInstance(sharp, 2), new EnchantmentInstance(sharp, 5)).getLevel(sharp));
      assertEquals(5, MinecraftUtils.makeEnchantComponent(new EnchantmentInstance(sharp, 5), new EnchantmentInstance(sharp, 2)).getLevel(sharp));
   }

   @Test
   void enchantComponentSkipsNonPositiveLevels(){
      Holder<Enchantment> sharp = enchantment("sharp");
      assertTrue(MinecraftUtils.makeEnchantComponent(new EnchantmentInstance(sharp, 0)).isEmpty());
   }

   @Test
   void matchingItemsFromContainerComp(){
      ItemStack bundle = new ItemStack(Items.SHULKER_BOX);
      bundle.set(DataComponents.CONTAINER, contents(new ItemStack(Items.DIAMOND, 3), ItemStack.EMPTY, new ItemStack(Items.STONE), new ItemStack(Items.DIAMOND, 10)));
      List<ItemStackTemplate> diamonds = MinecraftUtils.getMatchingItemsFromContainerComp(bundle, Items.DIAMOND);
      assertEquals(2, diamonds.size());
      assertEquals(3, diamonds.get(0).count());
      assertEquals(10, diamonds.get(1).count());
      assertTrue(MinecraftUtils.getMatchingItemsFromContainerComp(bundle, Items.APPLE).isEmpty());
   }

   @Test
   void matchingItemsOfItemWithoutContainerIsEmpty(){
      assertTrue(MinecraftUtils.getMatchingItemsFromContainerComp(new ItemStack(Items.STICK), Items.STICK).isEmpty());
   }

   @Test
   void tryAddAppendsToAnEmptyContainer(){
      ItemStack stack = new ItemStack(Items.DIAMOND, 5);
      Pair<ItemContainerContents, ItemStack> result = MinecraftUtils.tryAddStackToContainerComp(ItemContainerContents.EMPTY, 3, stack);
      assertSame(stack, result.getSecond());
      assertTrue(result.getSecond().isEmpty());
      List<ItemStack> items = items(result.getFirst());
      assertEquals(1, items.size());
      assertEquals(5, items.getFirst().getCount());
   }

   @Test
   void tryAddTopsUpExistingStacks(){
      ItemContainerContents container = contents(new ItemStack(Items.DIAMOND, 60), new ItemStack(Items.STONE, 64), new ItemStack(Items.DIAMOND, 62));
      Pair<ItemContainerContents, ItemStack> result = MinecraftUtils.tryAddStackToContainerComp(container, 3, new ItemStack(Items.DIAMOND, 6));
      assertTrue(result.getSecond().isEmpty());
      List<ItemStack> items = items(result.getFirst());
      assertEquals(64, items.get(0).getCount());
      assertEquals(64, items.get(2).getCount());
   }

   @Test
   void tryAddFillsGapsBeforeAppending(){
      ItemContainerContents container = contents(new ItemStack(Items.STONE), ItemStack.EMPTY, new ItemStack(Items.DIRT));
      Pair<ItemContainerContents, ItemStack> result = MinecraftUtils.tryAddStackToContainerComp(container, 5, new ItemStack(Items.APPLE, 2));
      List<ItemStack> items = items(result.getFirst());
      assertEquals(3, items.size());
      assertTrue(items.get(1).is(Items.APPLE));
      assertEquals(2, items.get(1).getCount());
   }

   @Test
   void tryAddRespectsTheSlotLimit(){
      ItemContainerContents container = contents(new ItemStack(Items.STONE), new ItemStack(Items.DIAMOND, 63));
      ItemStack stack = new ItemStack(Items.DIAMOND, 5);
      Pair<ItemContainerContents, ItemStack> result = MinecraftUtils.tryAddStackToContainerComp(container, 2, stack);
      assertEquals(4, result.getSecond().getCount());
      List<ItemStack> items = items(result.getFirst());
      assertEquals(2, items.size());
      assertEquals(64, items.get(1).getCount());
   }

   @Test
   void tryAddDoesNotMutateTheOriginalContainer(){
      ItemContainerContents container = contents(new ItemStack(Items.DIAMOND, 10));
      MinecraftUtils.tryAddStackToContainerComp(container, 3, new ItemStack(Items.DIAMOND, 5));
      assertEquals(10, items(container).getFirst().getCount());
   }

   @Test
   void tryAddOfEmptyStackKeepsContents(){
      ItemContainerContents container = contents(new ItemStack(Items.DIAMOND, 10));
      Pair<ItemContainerContents, ItemStack> result = MinecraftUtils.tryAddStackToContainerComp(container, 3, ItemStack.EMPTY);
      assertEquals(container, result.getFirst());
      assertTrue(result.getSecond().isEmpty());
   }

   @Test
   void parseItemOrTagOfInvalidIdentifierIsNull(){
      assertNull(MinecraftUtils.parseItemOrTag("Not Valid!"));
      assertNull(MinecraftUtils.parseItemOrTag("#Not Valid!"));
   }
}
