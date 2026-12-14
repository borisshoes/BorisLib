package net.borisshoes.borislib.gui;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

class GuiFilterTest {

   private static class NumberFilter extends GuiFilter<Integer> {
      static final List<NumberFilter> FILTERS = new ArrayList<>();
      static final NumberFilter ALL = new NumberFilter("gui.test.all", 0xFFFFFF, n -> true);
      static final NumberFilter EVEN = new NumberFilter("gui.test.even", 0x55FF55, n -> n % 2 == 0);
      static final NumberFilter POSITIVE = new NumberFilter("gui.test.positive", 0x5555FF, n -> n > 0);

      private NumberFilter(String key, int color, Predicate<Integer> predicate){
         super(key, color, predicate);
         FILTERS.add(this);
      }

      @Override
      protected List<NumberFilter> getList(){
         return FILTERS;
      }

      @Override
      public NumberFilter getStaticDefault(){
         return ALL;
      }
   }

   @Test
   void matchesUsesThePredicate(){
      assertTrue(NumberFilter.EVEN.matches(4));
      assertFalse(NumberFilter.EVEN.matches(3));
      assertTrue(NumberFilter.EVEN.matches(0));
      assertTrue(NumberFilter.ALL.matches(-7));
      assertFalse(NumberFilter.POSITIVE.matches(0));
   }

   @Test
   void predicateFiltersAStream(){
      List<Integer> numbers = List.of(-2, -1, 0, 1, 2, 3, 4);
      assertEquals(List.of(-2, 0, 2, 4), numbers.stream().filter(NumberFilter.EVEN.getPredicate()).toList());
      assertEquals(List.of(1, 2, 3, 4), numbers.stream().filter(NumberFilter.POSITIVE.getPredicate()).toList());
   }

   @Test
   void cycleMovesThroughTheFilters(){
      assertSame(NumberFilter.EVEN, NumberFilter.ALL.cycle(NumberFilter.ALL, false));
      assertSame(NumberFilter.POSITIVE, NumberFilter.ALL.cycle(NumberFilter.EVEN, false));
      assertSame(NumberFilter.ALL, NumberFilter.ALL.cycle(NumberFilter.POSITIVE, false));
      assertSame(NumberFilter.POSITIVE, NumberFilter.ALL.cycle(NumberFilter.ALL, true));
   }

   @Test
   void defaultIsTheFirstFilter(){
      assertSame(NumberFilter.ALL, NumberFilter.POSITIVE.getDefault());
   }
}
