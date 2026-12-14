package net.borisshoes.borislib.utils;

import com.mojang.datafixers.util.Pair;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AlgoUtilsTest {
   private static final UUID BLANK = UUID.fromString("00000000-0000-4000-8000-000000000000");

   private static List<Integer> range(int size){
      List<Integer> list = new ArrayList<>();
      for(int i = 0; i < size; i++){
         list.add(i);
      }
      return list;
   }

   @Test
   void weightedOptionIsDeterministicForASeed(){
      List<Pair<String, Integer>> options = List.of(Pair.of("a", 3), Pair.of("b", 5), Pair.of("c", 2));
      for(long seed = 0; seed < 50; seed++){
         assertEquals(AlgoUtils.getWeightedOption(options, seed), AlgoUtils.getWeightedOption(options, seed));
      }
   }

   @Test
   void weightedOptionWithOneOptionAlwaysReturnsIt(){
      List<Pair<String, Integer>> options = List.of(Pair.of("only", 7));
      for(long seed = 0; seed < 20; seed++){
         assertEquals("only", AlgoUtils.getWeightedOption(options, seed));
      }
      assertEquals("only", AlgoUtils.getWeightedOption(options));
   }

   @Test
   void weightedOptionNeverPicksZeroOrNegativeWeights(){
      List<Pair<String, Integer>> options = List.of(Pair.of("zero", 0), Pair.of("negative", -4), Pair.of("picked", 1));
      for(long seed = 0; seed < 100; seed++){
         assertEquals("picked", AlgoUtils.getWeightedOption(options, seed));
      }
   }

   @Test
   void weightedOptionFollowsWeights(){
      List<Pair<String, Integer>> options = List.of(Pair.of("rare", 1), Pair.of("common", 9));
      int rare = 0;
      int samples = 10000;
      for(long seed = 0; seed < samples; seed++){
         if(AlgoUtils.getWeightedOption(options, seed).equals("rare")) rare++;
      }
      // Fixed seeds keep this deterministic; 10% expected
      assertTrue(rare > samples * 0.07 && rare < samples * 0.13, "rare picked " + rare + " times");
   }

   @Test
   void weightedOptionRejectsEmptyOptions(){
      assertThrows(IllegalArgumentException.class, () -> AlgoUtils.getWeightedOption(new ArrayList<Pair<String, Integer>>(), 1L));
      assertThrows(IllegalArgumentException.class, () -> AlgoUtils.getWeightedOption(List.of(Pair.of("zero", 0)), 1L));
   }

   @Test
   void randomlySpaceAssignsUniquePositionsInRange(){
      List<String> items = List.of("a", "b", "c", "d", "e");
      List<Pair<String, Integer>> spaced = AlgoUtils.randomlySpace(items, 20, 42L);
      assertEquals(items.size(), spaced.size());
      Set<Integer> positions = new HashSet<>();
      for(int i = 0; i < spaced.size(); i++){
         assertEquals(items.get(i), spaced.get(i).getFirst());
         int pos = spaced.get(i).getSecond();
         assertTrue(pos >= 0 && pos < 20);
         assertTrue(positions.add(pos), "duplicate position " + pos);
      }
   }

   @Test
   void randomlySpaceFillsEverySlotWhenSizesMatch(){
      List<Integer> items = range(10);
      List<Pair<Integer, Integer>> spaced = AlgoUtils.randomlySpace(items, 10, 7L);
      Set<Integer> positions = new HashSet<>();
      for(Pair<Integer, Integer> pair : spaced){
         positions.add(pair.getSecond());
      }
      assertEquals(new HashSet<>(range(10)), positions);
   }

   @Test
   void randomlySpaceIsDeterministicForASeed(){
      List<String> items = List.of("a", "b", "c");
      assertEquals(AlgoUtils.randomlySpace(items, 30, 99L), AlgoUtils.randomlySpace(items, 30, 99L));
   }

   @Test
   void randomlySpaceHandlesEmptyInputs(){
      assertTrue(AlgoUtils.randomlySpace(List.of(), 10, 1L).isEmpty());
      assertThrows(IllegalArgumentException.class, () -> AlgoUtils.randomlySpace(List.of("a"), 0, 1L));
   }

   @Test
   void listToPageSplitsIntoPages(){
      List<Integer> items = range(25);
      assertEquals(range(10), AlgoUtils.listToPage(items, 1, 10));
      assertEquals(List.of(10, 11, 12, 13, 14, 15, 16, 17, 18, 19), AlgoUtils.listToPage(items, 2, 10));
      assertEquals(List.of(20, 21, 22, 23, 24), AlgoUtils.listToPage(items, 3, 10));
   }

   @Test
   void listToPageOutOfRangeIsEmpty(){
      List<Integer> items = range(20);
      assertTrue(AlgoUtils.listToPage(items, 3, 10).isEmpty());
      assertTrue(AlgoUtils.listToPage(items, 100, 10).isEmpty());
      assertTrue(AlgoUtils.listToPage(new ArrayList<Integer>(), 1, 10).isEmpty());
   }

   @Test
   void listToPageNonPositivePageReturnsWholeList(){
      List<Integer> items = range(5);
      assertSame(items, AlgoUtils.listToPage(items, 0, 2));
      assertSame(items, AlgoUtils.listToPage(items, -3, 2));
   }

   @Test
   void convertToBase64PacksBitsMsbFirst(){
      assertEquals("", AlgoUtils.convertToBase64(""));
      assertEquals("/w==", AlgoUtils.convertToBase64("11111111"));
      assertEquals("AA==", AlgoUtils.convertToBase64("00000000"));
      assertEquals("AP8=", AlgoUtils.convertToBase64("0000000011111111"));
      assertEquals("tQ==", AlgoUtils.convertToBase64("10110101"));
   }

   @Test
   void convertToBase64PadsPartialBytesWithZeros(){
      // "1" becomes 0b10000000, "101" becomes 0b10100000
      assertEquals("gA==", AlgoUtils.convertToBase64("1"));
      assertEquals("oA==", AlgoUtils.convertToBase64("101"));
      assertEquals(AlgoUtils.convertToBase64("1111111110000000"), AlgoUtils.convertToBase64("111111111"));
   }

   @Test
   void getUUIDParsesValidStrings(){
      UUID uuid = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");
      assertEquals(uuid, AlgoUtils.getUUID(uuid.toString()));
   }

   @Test
   void getUUIDFallsBackToBlankUUID(){
      assertEquals(BLANK, AlgoUtils.getUUID("not a uuid"));
      assertEquals(BLANK, AlgoUtils.getUUID(""));
      assertEquals(BLANK, AlgoUtils.getUUID(null));
   }

   @Test
   void randomlySpaceRejectsTooFewPositions(){
      assertThrows(IllegalArgumentException.class, () -> AlgoUtils.randomlySpace(List.of("a", "b", "c"), 2, 1L));
      assertEquals(3, AlgoUtils.randomlySpace(List.of("a", "b", "c"), 3, 1L).size());
   }

   @Test
   void convertToBase64RejectsNonBinaryCharacters(){
      assertThrows(IllegalArgumentException.class, () -> AlgoUtils.convertToBase64("2a"));
      assertThrows(IllegalArgumentException.class, () -> AlgoUtils.convertToBase64("10 1"));
   }
}
