package net.borisshoes.borislib.gui;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GuiSortTest {

   private static class WordSort extends GuiSort<String> {
      static final List<WordSort> SORTS = new ArrayList<>();
      static final WordSort LENGTH = new WordSort("gui.test.length", 0xFFFFFF, Comparator.comparingInt(String::length));
      static final WordSort REVERSE = new WordSort("gui.test.reverse", 0xAAAAAA, Comparator.<String>naturalOrder().reversed());

      private WordSort(String key, int color, Comparator<String> comparator){
         super(key, color, comparator);
         SORTS.add(this);
      }

      @Override
      protected List<WordSort> getList(){
         return SORTS;
      }

      @Override
      public WordSort getStaticDefault(){
         return LENGTH;
      }
   }

   @Test
   void sortListSortsWithTheComparator(){
      assertEquals(List.of("c", "b", "a"), WordSort.REVERSE.sortList(List.of("a", "c", "b")));
   }

   @Test
   void sortListIsStable(){
      // Equal lengths keep their original order
      assertEquals(List.of("c", "bb", "aa", "ddd"), WordSort.LENGTH.sortList(List.of("ddd", "bb", "c", "aa")));
   }

   @Test
   void sortListReturnsACopy(){
      List<String> unsorted = new ArrayList<>(List.of("b", "a"));
      List<String> sorted = WordSort.REVERSE.sortList(unsorted);
      assertEquals(List.of("b", "a"), unsorted);
      assertNotSame(unsorted, sorted);
      sorted.add("z");
      assertEquals(2, unsorted.size());
   }

   @Test
   void sortListAcceptsImmutableAndEmptyLists(){
      assertEquals(List.of(), WordSort.LENGTH.sortList(List.of()));
      assertEquals(List.of("x"), WordSort.LENGTH.sortList(List.of("x")));
   }

   @Test
   void comparatorIsExposed(){
      assertTrue(WordSort.LENGTH.getComparator().compare("a", "bb") < 0);
   }

   @Test
   void cycleMovesThroughTheSorts(){
      assertSame(WordSort.REVERSE, WordSort.LENGTH.cycle(WordSort.LENGTH, false));
      assertSame(WordSort.LENGTH, WordSort.LENGTH.cycle(WordSort.REVERSE, false));
      assertSame(WordSort.REVERSE, WordSort.LENGTH.cycle(WordSort.LENGTH, true));
   }
}
