package net.borisshoes.borislib.utils;

import net.borisshoes.borislib.TestBootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

import static org.junit.jupiter.api.Assertions.*;

class ItemContainerContentsMutableTest {

   @BeforeAll
   static void bootstrap(){
      // Item stacks need their default components bound
      TestBootstrap.init();
   }

   private static ItemStack stack(int count){
      return new ItemStack(Items.DIAMOND, count);
   }

   private static ItemContainerContentsMutable container(ItemStack... items){
      return new ItemContainerContentsMutable(new ArrayList<>(List.of(items)));
   }

   @Test
   void listConstructorCopiesTheList(){
      List<ItemStack> items = new ArrayList<>(List.of(stack(1)));
      ItemContainerContentsMutable container = new ItemContainerContentsMutable(items);
      items.add(stack(2));
      assertEquals(1, container.getItems().size());
      assertEquals(-1, container.getMaxSlots());
      assertNull(container.getPredicate());
   }

   @Test
   void varargsConstructorKeepsOrder(){
      ItemContainerContentsMutable container = new ItemContainerContentsMutable(stack(1), ItemStack.EMPTY, new ItemStack(Items.STONE));
      assertEquals(3, container.getItems().size());
      assertTrue(container.getItem(1).isEmpty());
      assertTrue(container.getItem(2).is(Items.STONE));
   }

   @Test
   void componentConstructorCopiesItems(){
      ItemContainerContents component = ItemContainerContents.fromItems(List.of(stack(3), ItemStack.EMPTY, new ItemStack(Items.STONE, 5)));
      ItemContainerContentsMutable container = ItemContainerContentsMutable.fromComponent(component);
      assertEquals(3, container.getItems().size());
      assertEquals(3, container.getItem(0).getCount());
      assertTrue(container.getItem(1).isEmpty());
      container.getItem(0).setCount(1);
      assertEquals(3, ItemContainerContentsMutable.fromComponent(component).getItem(0).getCount());
   }

   @Test
   void sizedComponentConstructorPadsAndLimits(){
      ItemContainerContents component = ItemContainerContents.fromItems(List.of(stack(1), stack(2)));
      ItemContainerContentsMutable container = ItemContainerContentsMutable.fromComponent(component, 5);
      assertEquals(5, container.getItems().size());
      assertEquals(5, container.getMaxSlots());
      assertEquals(2, container.getItem(1).getCount());
      assertTrue(container.getItem(4).isEmpty());
      assertFalse(container.addItem(stack(1)));
   }

   @Test
   void sizedComponentConstructorTruncatesLargerContents(){
      ItemContainerContents component = ItemContainerContents.fromItems(List.of(stack(1), stack(2), stack(3)));
      ItemContainerContentsMutable container = ItemContainerContentsMutable.fromComponent(component, 2);
      assertEquals(2, container.getItems().size());
      assertEquals(2, container.getItem(1).getCount());
   }

   @Test
   void setItemRespectsBoundsAndMaxSlots(){
      ItemContainerContentsMutable container = container(stack(1), stack(2), stack(3));
      assertTrue(container.setItem(1, stack(10)));
      assertEquals(10, container.getItem(1).getCount());
      assertFalse(container.setItem(-1, stack(1)));
      assertFalse(container.setItem(3, stack(1)));
      container.setMaxSlots(2);
      assertFalse(container.setItem(2, stack(1)));
      assertEquals(3, container.getItems().get(2).getCount());
   }

   @Test
   void setItemConsultsThePredicate(){
      ItemContainerContentsMutable container = container(stack(1)).setPredicate((stack, items) -> stack.is(Items.DIAMOND));
      assertFalse(container.setItem(0, new ItemStack(Items.STONE)));
      assertTrue(container.getItem(0).is(Items.DIAMOND));
      assertTrue(container.setItem(0, stack(5)));
   }

   @Test
   void addItemRespectsMaxSlotsAndPredicate(){
      ItemContainerContentsMutable container = container().setMaxSlots(2);
      assertTrue(container.addItem(stack(1)));
      assertTrue(container.addItem(ItemStack.EMPTY));
      assertFalse(container.addItem(stack(1)));
      container.setMaxSlots(-1).setPredicate((stack, items) -> items.size() < 3);
      assertTrue(container.addItem(stack(1)));
      assertFalse(container.addItem(stack(1)));
      assertEquals(3, container.getItems().size());
   }

   @Test
   void predicateSeesTheLiveItemList(){
      List<List<ItemStack>> seen = new ArrayList<>();
      ItemContainerContentsMutable container = container(stack(1));
      container.setPredicate((stack, items) -> {
         seen.add(items);
         return true;
      });
      container.addItem(stack(2));
      assertSame(container.getItems(), seen.getFirst());
   }

   @Test
   void getItemReturnsEmptyOutsideValidSlots(){
      ItemContainerContentsMutable container = container(stack(1), stack(2));
      assertTrue(container.getItem(-1).isEmpty());
      assertTrue(container.getItem(2).isEmpty());
      container.setMaxSlots(1);
      assertTrue(container.getItem(1).isEmpty());
      assertFalse(container.getItem(0).isEmpty());
   }

   @Test
   void getItemsIsLive(){
      ItemContainerContentsMutable container = container();
      container.getItems().add(stack(4));
      assertEquals(4, container.getItem(0).getCount());
   }

   @Test
   void nonEmptyViewsSkipEmptyStacks(){
      ItemContainerContentsMutable container = container(stack(1), ItemStack.EMPTY, stack(3), new ItemStack(Items.STONE, 0));
      assertEquals(2, container.getNonEmpty().size());
      assertEquals(2, container.getNonEmptyCopy().size());
      assertEquals(2, container.getNonEmptyCopyStream().count());
      assertEquals(4, container.getAllCopy().size());
      assertEquals(4, container.getAllCopyStream().count());
   }

   @Test
   void copiesAreIndependent(){
      ItemContainerContentsMutable container = container(stack(5));
      container.getAllCopy().getFirst().setCount(1);
      container.getNonEmptyCopy().getFirst().setCount(1);
      assertEquals(5, container.getItem(0).getCount());
      assertSame(container.getItems().getFirst(), container.getNonEmpty().getFirst());
   }

   @Test
   void toImmutableRoundTrips(){
      ItemContainerContentsMutable container = container(stack(3), ItemStack.EMPTY, new ItemStack(Items.STONE, 7));
      ItemContainerContents component = container.toImmutable();
      ItemContainerContentsMutable back = ItemContainerContentsMutable.fromComponent(component);
      assertEquals(3, back.getItems().size());
      for(int i = 0; i < 3; i++){
         assertTrue(ItemStack.matches(container.getItem(i), back.getItem(i)), "slot " + i);
      }
      assertEquals(ItemContainerContents.EMPTY, container().toImmutable());
   }

   @Test
   void removeFirstAndLastNonEmpty(){
      ItemContainerContentsMutable container = container(ItemStack.EMPTY, stack(1), new ItemStack(Items.STONE, 2), ItemStack.EMPTY);
      ItemStack first = container.tryRemoveFirstNonEmpty();
      assertTrue(first.is(Items.DIAMOND));
      assertEquals(1, first.getCount());
      assertTrue(container.getItem(1).isEmpty());
      ItemStack last = container.tryRemoveLastNonEmpty();
      assertTrue(last.is(Items.STONE));
      assertEquals(2, last.getCount());
      assertTrue(container.getItem(2).isEmpty());
      assertTrue(container.tryRemoveFirstNonEmpty().isEmpty());
      assertTrue(container.tryRemoveLastNonEmpty().isEmpty());
      assertEquals(4, container.getItems().size());
   }

   @Test
   void tryAddTopsUpExistingStacksFirst(){
      ItemContainerContentsMutable container = container(stack(60), ItemStack.EMPTY, stack(10));
      ItemStack toAdd = stack(20);
      ItemStack remaining = container.tryAddStackToContainerComp(toAdd);
      assertSame(toAdd, remaining);
      assertTrue(remaining.isEmpty());
      assertEquals(64, container.getItem(0).getCount());
      assertTrue(container.getItem(1).isEmpty());
      assertEquals(26, container.getItem(2).getCount());
   }

   @Test
   void tryAddFillsEmptySlotsBeforeAppending(){
      ItemContainerContentsMutable container = container(new ItemStack(Items.STONE, 64), ItemStack.EMPTY);
      assertTrue(container.tryAddStackToContainerComp(stack(5)).isEmpty());
      assertEquals(2, container.getItems().size());
      assertEquals(5, container.getItem(1).getCount());
      assertTrue(container.tryAddStackToContainerComp(new ItemStack(Items.APPLE, 3)).isEmpty());
      assertEquals(3, container.getItems().size());
      assertTrue(container.getItem(2).is(Items.APPLE));
   }

   @Test
   void tryAddStopsAtMaxSlots(){
      ItemContainerContentsMutable container = container(stack(63), new ItemStack(Items.STONE, 64)).setMaxSlots(2);
      ItemStack remaining = container.tryAddStackToContainerComp(stack(10));
      assertEquals(9, remaining.getCount());
      assertEquals(64, container.getItem(0).getCount());
      assertEquals(2, container.getItems().size());
   }

   @Test
   void tryAddDoesNotCombineDifferentOrUnstackableItems(){
      ItemContainerContentsMutable container = container(new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.STONE, 10)).setMaxSlots(2);
      ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
      assertEquals(1, container.tryAddStackToContainerComp(sword).getCount());
      assertEquals(1, container.getItem(0).getCount());
      assertEquals(5, container.tryAddStackToContainerComp(stack(5)).getCount());
   }

   @Test
   void tryAddOnlyConsultsPredicateForNewSlots(){
      // At most one distinct item type
      BiPredicate<ItemStack, List<ItemStack>> predicate = (stack, items) -> items.stream().noneMatch(s -> !s.isEmpty());
      ItemContainerContentsMutable container = container(stack(10)).setPredicate(predicate);
      ItemStack topUp = stack(54);
      assertTrue(container.tryAddStackToContainerComp(topUp).isEmpty());
      assertEquals(64, container.getItem(0).getCount());
      ItemStack overflow = stack(5);
      assertEquals(5, container.tryAddStackToContainerComp(overflow).getCount());
      assertEquals(1, container.getItems().size());
   }

   @Test
   void tryAddOfEmptyStackDoesNothing(){
      ItemContainerContentsMutable container = container(stack(1));
      assertTrue(container.tryAddStackToContainerComp(ItemStack.EMPTY).isEmpty());
      assertEquals(1, container.getItems().size());
   }

   @Test
   void canInsertPerfectlyMatchesTryAdd(){
      ItemContainerContentsMutable container = container(stack(60), new ItemStack(Items.STONE, 64)).setMaxSlots(2);
      assertTrue(container.canInsertPerfectly(ItemStack.EMPTY));
      assertTrue(container.canInsertPerfectly(stack(4)));
      assertFalse(container.canInsertPerfectly(stack(5)));
      assertFalse(container.canInsertPerfectly(new ItemStack(Items.APPLE)));
      container.setMaxSlots(3);
      assertTrue(container.canInsertPerfectly(new ItemStack(Items.APPLE)));
      container.setMaxSlots(-1);
      assertTrue(container.canInsertPerfectly(stack(500)));
   }

   @Test
   void canInsertPerfectlyCountsEmptySlots(){
      ItemContainerContentsMutable container = container(new ItemStack(Items.STONE, 64), ItemStack.EMPTY).setMaxSlots(2);
      assertTrue(container.canInsertPerfectly(stack(10)));
   }

   @Test
   void canInsertPerfectlyConsultsPredicateOnlyForNewSlots(){
      ItemContainerContentsMutable container = container(stack(10)).setPredicate((stack, items) -> false);
      assertTrue(container.canInsertPerfectly(stack(54)));
      assertFalse(container.canInsertPerfectly(stack(55)));
   }

   @Test
   void hashCodeFollowsContents(){
      ItemContainerContentsMutable a = container(stack(3), new ItemStack(Items.STONE));
      ItemContainerContentsMutable b = container(stack(3), new ItemStack(Items.STONE));
      assertEquals(a.hashCode(), b.hashCode());
   }
}
