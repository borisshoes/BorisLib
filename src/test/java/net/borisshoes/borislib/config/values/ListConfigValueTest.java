package net.borisshoes.borislib.config.values;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.StringRepresentable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ListConfigValueTest {

   private enum Shape implements StringRepresentable {
      CIRCLE,
      SQUARE;

      @Override
      public String getSerializedName(){
         return name().toLowerCase();
      }
   }

   @BeforeAll
   static void bootstrap(){
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static ListConfigValue<Integer, IntConfigValue> ints(){
      return new ListConfigValue<>("ids", List.of(1, 2), new IntConfigValue("id", 0, new IntConfigValue.IntLimits(0, 10)));
   }

   private static ListConfigValue<String, StringConfigValue> strings(){
      return new ListConfigValue<>("names", List.of("a"), new StringConfigValue("name", ""));
   }

   @Test
   void parsesBracketedAndBareLists(){
      ListConfigValue<Integer, IntConfigValue> value = ints();
      assertEquals(List.of(1, 2, 3), value.getFromString("[1, 2, 3]"));
      assertEquals(List.of(1, 2, 3), value.getFromString("1, 2, 3"));
      assertEquals(List.of(5), value.getFromString("[ 5 ]"));
      assertEquals(List.of(4, 5), value.getFromString("  [4,5]  "));
   }

   @Test
   void commasAndWhitespaceAreInterchangeableSeparators(){
      assertEquals(List.of(1, 2, 3, 4), ints().getFromString("1 2,3 ,  4"));
      assertEquals(List.of("a", "b"), strings().getFromString("a b"));
   }

   @Test
   void emptyInputGivesAnEmptyList(){
      assertEquals(List.of(), ints().getFromString(""));
      assertEquals(List.of(), ints().getFromString("[]"));
      assertEquals(List.of(), ints().getFromString("[   ]"));
   }

   @Test
   void elementsAreParsedAndClampedByTheElementType(){
      assertEquals(List.of(0, 10, 7), ints().getFromString("-4, 99, 7"));
   }

   @Test
   void anyBadElementFallsBackToTheWholeDefault(){
      // Pins current behaviour: the default is returned, not null, so the bad text is not reported as invalid
      ListConfigValue<Integer, IntConfigValue> value = ints();
      assertEquals(List.of(1, 2), value.getFromString("1, x, 3"));
      assertEquals(List.of(1, 2), value.getFromString("1.5"));
   }

   @Test
   void parsedListIsAFreshMutableCopy(){
      List<Integer> parsed = ints().getFromString("1, 2");
      assertInstanceOf(ArrayList.class, parsed);
      parsed.add(3);
      assertEquals(List.of(1, 2, 3), parsed);
   }

   @Test
   void parsesEnumElementsThroughTheEnumType(){
      ListConfigValue<Shape, EnumConfigValue<Shape>> value = new ListConfigValue<>("shapes", List.of(), new EnumConfigValue<>("shape", Shape.CIRCLE, Shape.class));
      assertEquals(List.of(Shape.SQUARE, Shape.CIRCLE, Shape.SQUARE), value.getFromString("square, CIRCLE, SQUARE"));
      // Unknown names become the element default rather than failing the list
      assertEquals(List.of(Shape.CIRCLE), value.getFromString("triangle"));
      value.setValue(List.of(Shape.SQUARE, Shape.CIRCLE));
      // List elements are written with toString, which is the Java name here
      assertEquals("SQUARE, CIRCLE", value.getValueString());
      assertEquals(List.of(Shape.SQUARE, Shape.CIRCLE), value.getFromString(value.getValueString()));
   }

   @Test
   void argumentTypeTakesTheRestOfTheInput() throws CommandSyntaxException{
      StringReader reader = new StringReader("1, 2 3");
      assertEquals("1, 2 3", ints().getArgumentType().parse(reader));
      assertFalse(reader.canRead());
   }

   @Test
   void suggestsNothing(){
      assertTrue(ints().getSuggestions(null, new SuggestionsBuilder("", 0)).join().isEmpty());
   }

   @Test
   void valueStringJoinsWithCommas(){
      ListConfigValue<Integer, IntConfigValue> value = ints();
      assertEquals("1, 2", value.getValueString());
      value.setValue(List.of(3, 4, 5));
      assertEquals("3, 4, 5", value.getValueString());
      assertEquals("1, 2", value.getDefaultValueString());
      value.setValue(List.of());
      assertEquals("", value.getValueString());
      value.setValue(null);
      assertEquals("1, 2", value.getValueString());
   }

   @Test
   void valueStringRoundTrips(){
      ListConfigValue<Integer, IntConfigValue> value = ints();
      List<List<Integer>> samples = List.of(List.of(), List.of(0), List.of(10, 0, 5, 5));
      for(List<Integer> sample : samples){
         value.setValue(sample);
         assertEquals(sample, value.getFromString(value.getValueString()));
      }
   }

   @Test
   void stringsWithSpacesDoNotRoundTrip(){
      // Whitespace separates elements, so an element containing a space is split on the way back in
      ListConfigValue<String, StringConfigValue> value = strings();
      value.setValue(List.of("two words", "one"));
      assertEquals(List.of("two", "words", "one"), value.getFromString(value.getValueString()));
   }
}
