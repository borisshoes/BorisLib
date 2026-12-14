package net.borisshoes.borislib.gui;

import eu.pb4.sgui.api.ClickType;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import org.apache.commons.lang3.function.TriConsumer;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

class PagedMultiGuiTest {

   private static class NameSort extends GuiSort<String> {
      static final List<NameSort> SORTS = new ArrayList<>();
      static final NameSort ALPHABETICAL = new NameSort("gui.test.alphabetical", Comparator.naturalOrder());
      static final NameSort LENGTH = new NameSort("gui.test.length", Comparator.comparingInt(String::length));

      private NameSort(String key, Comparator<String> comparator){
         super(key, 0xFFFFFF, comparator);
         SORTS.add(this);
      }

      @Override
      protected List<NameSort> getList(){
         return SORTS;
      }

      @Override
      public NameSort getStaticDefault(){
         return ALPHABETICAL;
      }
   }

   private static class NameFilter extends GuiFilter<String> {
      static final List<NameFilter> FILTERS = new ArrayList<>();
      static final NameFilter ALL = new NameFilter("gui.test.all", name -> true);
      static final NameFilter STARTS_WITH_B = new NameFilter("gui.test.b", name -> name.startsWith("b"));

      private NameFilter(String key, Predicate<String> predicate){
         super(key, 0xFFFFFF, predicate);
         FILTERS.add(this);
      }

      @Override
      protected List<NameFilter> getList(){
         return FILTERS;
      }

      @Override
      public NameFilter getStaticDefault(){
         return ALL;
      }
   }

   private static final BiFunction<String, Integer, GuiElementBuilder> BUILDER = (name, index) -> null;
   private static final TriConsumer<String, Integer, ClickType> CLICK = (name, index, click) -> {};

   private static PagedMultiGui.GuiMode<String> mode(List<String> items, GuiSort<String> sort, GuiFilter<String> filter){
      return new PagedMultiGui.GuiMode<>(items, BUILDER, CLICK, sort, filter);
   }

   @Test
   void keepsWhatItWasBuiltWith(){
      List<String> items = List.of("a");
      PagedMultiGui.GuiMode<String> mode = mode(items, NameSort.LENGTH, NameFilter.ALL);
      assertSame(items, mode.getItems());
      assertSame(BUILDER, mode.getElemBuilder());
      assertSame(CLICK, mode.getElemClickFunction());
      assertSame(NameSort.LENGTH, mode.getCurSort());
      assertSame(NameFilter.ALL, mode.getCurFilter());
      assertEquals(1, mode.getPageNum());
   }

   @Test
   void withoutSortOrFilterItemsPassThrough(){
      assertEquals(List.of("c", "a", "b"), mode(List.of("c", "a", "b"), null, null).getFilteredItems());
   }

   @Test
   void filtersThenSorts(){
      PagedMultiGui.GuiMode<String> mode = mode(List.of("bbb", "apple", "b", "banana", "bb"), NameSort.LENGTH, NameFilter.STARTS_WITH_B);
      assertEquals(List.of("b", "bb", "bbb", "banana"), mode.getFilteredItems());
      // The base list is untouched
      assertEquals(List.of("bbb", "apple", "b", "banana", "bb"), mode.getItems());
   }

   @Test
   void changingSortOrFilterChangesTheResult(){
      PagedMultiGui.GuiMode<String> mode = mode(List.of("bbb", "apple", "b"), NameSort.ALPHABETICAL, NameFilter.ALL);
      assertEquals(List.of("apple", "b", "bbb"), mode.getFilteredItems());
      mode.setCurSort(NameSort.LENGTH);
      assertEquals(List.of("b", "bbb", "apple"), mode.getFilteredItems());
      mode.setCurFilter(NameFilter.STARTS_WITH_B);
      assertEquals(List.of("b", "bbb"), mode.getFilteredItems());
      mode.setCurSort(null);
      mode.setCurFilter(null);
      assertEquals(List.of("bbb", "apple", "b"), mode.getFilteredItems());
   }

   @Test
   void filteredItemsAreRecomputedFromTheLiveList(){
      List<String> items = new ArrayList<>(List.of("b"));
      PagedMultiGui.GuiMode<String> mode = mode(items, NameSort.ALPHABETICAL, null);
      assertEquals(List.of("b"), mode.getFilteredItems());
      items.add("a");
      assertEquals(List.of("a", "b"), mode.getFilteredItems());
      mode.setItems(List.of("z", "y"));
      assertEquals(List.of("y", "z"), mode.getFilteredItems());
   }

   @Test
   void filteredItemsAreUnmodifiable(){
      List<String> filtered = mode(new ArrayList<>(List.of("a")), null, null).getFilteredItems();
      assertThrows(UnsupportedOperationException.class, () -> filtered.add("b"));
   }

   @Test
   void pageSourceOutsideABuildIsFresh(){
      List<String> items = new ArrayList<>(List.of("a"));
      PagedMultiGui.GuiMode<String> mode = mode(items, null, null);
      assertEquals(List.of("a"), mode.pageSource());
      items.add("b");
      assertEquals(List.of("a", "b"), mode.pageSource());
   }

   @Test
   void pageNumIsStoredAsGiven(){
      // Clamping into range happens when the page is built
      PagedMultiGui.GuiMode<String> mode = mode(List.of(), null, null);
      mode.setPageNum(7);
      assertEquals(7, mode.getPageNum());
      mode.setPageNum(-1);
      assertEquals(-1, mode.getPageNum());
   }
}
