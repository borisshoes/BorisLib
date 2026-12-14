package net.borisshoes.borislib.gui;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GuiFilterSortTest {

   private static class LengthSort extends GuiSort<String> {
      static final List<LengthSort> SORTS = new ArrayList<>();
      static final LengthSort SHORTEST = new LengthSort("gui.test.shortest", 0x55FFFF, Comparator.comparingInt(String::length));
      static final LengthSort LONGEST = new LengthSort("gui.test.longest", 0xFF5555, Comparator.comparingInt(String::length).reversed());
      static final LengthSort ALPHABETICAL = new LengthSort("gui.test.alphabetical", 0x55FF55, Comparator.naturalOrder());

      private LengthSort(String key, int color, Comparator<String> comparator){
         super(key, color, comparator);
         SORTS.add(this);
      }

      @Override
      protected List<LengthSort> getList(){
         return SORTS;
      }

      @Override
      public LengthSort getStaticDefault(){
         return SHORTEST;
      }
   }

   private static class SoloSort extends GuiSort<String> {
      static final List<SoloSort> SORTS = new ArrayList<>();
      static final SoloSort ONLY = new SoloSort();

      private SoloSort(){
         super("gui.test.only", 0xFFFFFF, Comparator.naturalOrder());
         SORTS.add(this);
      }

      @Override
      protected List<SoloSort> getList(){
         return SORTS;
      }

      @Override
      public SoloSort getStaticDefault(){
         return ONLY;
      }
   }

   @Test
   void cyclesForwardAndWraps(){
      assertSame(LengthSort.LONGEST, LengthSort.SHORTEST.cycle(LengthSort.SHORTEST, false));
      assertSame(LengthSort.ALPHABETICAL, LengthSort.SHORTEST.cycle(LengthSort.LONGEST, false));
      assertSame(LengthSort.SHORTEST, LengthSort.SHORTEST.cycle(LengthSort.ALPHABETICAL, false));
   }

   @Test
   void cyclesBackwardAndWraps(){
      assertSame(LengthSort.ALPHABETICAL, LengthSort.SHORTEST.cycle(LengthSort.SHORTEST, true));
      assertSame(LengthSort.SHORTEST, LengthSort.SHORTEST.cycle(LengthSort.LONGEST, true));
      assertSame(LengthSort.LONGEST, LengthSort.SHORTEST.cycle(LengthSort.ALPHABETICAL, true));
   }

   @Test
   void cyclingDependsOnTheArgumentNotTheReceiver(){
      assertSame(LengthSort.ALPHABETICAL, LengthSort.ALPHABETICAL.cycle(LengthSort.LONGEST, false));
      assertSame(LengthSort.ALPHABETICAL, LengthSort.LONGEST.cycle(LengthSort.LONGEST, false));
   }

   @Test
   void fullCycleReturnsToTheStart(){
      LengthSort sort = LengthSort.LONGEST;
      for(int i = 0; i < LengthSort.SORTS.size(); i++){
         sort = sort.cycle(sort, false);
      }
      assertSame(LengthSort.LONGEST, sort);
      for(int i = 0; i < LengthSort.SORTS.size(); i++){
         sort = sort.cycle(sort, true);
      }
      assertSame(LengthSort.LONGEST, sort);
   }

   @Test
   void unknownOrNullSortCyclesToTheFirst(){
      assertSame(LengthSort.SHORTEST, LengthSort.LONGEST.cycle(null, false));
      assertSame(LengthSort.SHORTEST, LengthSort.LONGEST.cycle(null, true));
   }

   @Test
   void singleEntryCyclesToItself(){
      assertSame(SoloSort.ONLY, SoloSort.ONLY.cycle(SoloSort.ONLY, false));
      assertSame(SoloSort.ONLY, SoloSort.ONLY.cycle(SoloSort.ONLY, true));
   }

   @Test
   void defaultIsTheFirstRegistered(){
      assertSame(LengthSort.SHORTEST, LengthSort.ALPHABETICAL.getDefault());
      assertSame(LengthSort.SHORTEST, LengthSort.ALPHABETICAL.getStaticDefault());
   }

   @Test
   void labelIsTheColoredTranslation(){
      Component label = LengthSort.LONGEST.getColoredLabel();
      TranslatableContents contents = assertInstanceOf(TranslatableContents.class, label.getContents());
      assertEquals("gui.test.longest", contents.getKey());
      assertEquals(0xFF5555, label.getStyle().getColor().getValue());
      assertEquals(0xFF5555, LengthSort.LONGEST.getColor());
   }
}
