package net.borisshoes.borislib.config.values;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.borisshoes.borislib.config.ConfigValue;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IntConfigValueTest {

   @BeforeAll
   static void bootstrap(){
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static IntConfigValue limited(int min, int max){
      return new IntConfigValue("count", min, new IntConfigValue.IntLimits(min, max));
   }

   private static Object parseArgument(ConfigValue<?> value, String input) throws CommandSyntaxException{
      return value.getArgumentType().parse(new StringReader(input));
   }

   private static List<String> suggest(ConfigValue<?> value, String remaining){
      return value.getSuggestions(null, new SuggestionsBuilder(remaining, 0)).join().getList().stream().map(Suggestion::getText).toList();
   }

   @Test
   void parsesPlainIntegers(){
      IntConfigValue value = new IntConfigValue("count", 3);
      assertEquals(42, value.getFromString("42"));
      assertEquals(-7, value.getFromString("-7"));
      assertEquals(7, value.getFromString("+7"));
      assertEquals(Integer.MIN_VALUE, value.getFromString(String.valueOf(Integer.MIN_VALUE)));
      assertEquals(Integer.MAX_VALUE, value.getFromString(String.valueOf(Integer.MAX_VALUE)));
   }

   @Test
   void clampsToLimits(){
      IntConfigValue value = limited(0, 10);
      assertEquals(0, value.getFromString("-1"));
      assertEquals(0, value.getFromString("0"));
      assertEquals(5, value.getFromString("5"));
      assertEquals(10, value.getFromString("10"));
      assertEquals(10, value.getFromString("11"));
      assertEquals(10, value.getFromString(String.valueOf(Integer.MAX_VALUE)));
      assertEquals(0, value.getFromString(String.valueOf(Integer.MIN_VALUE)));
   }

   @Test
   void minOnlyLimitsClampBelowOnly(){
      IntConfigValue value = new IntConfigValue("count", 1, new IntConfigValue.IntLimits(1));
      assertEquals(1, value.getFromString("0"));
      assertEquals(1, value.getFromString("-50"));
      assertEquals(Integer.MAX_VALUE, value.getFromString(String.valueOf(Integer.MAX_VALUE)));
   }

   @Test
   void equalMinAndMaxPinTheValue(){
      IntConfigValue value = limited(5, 5);
      assertEquals(5, value.getFromString("-100"));
      assertEquals(5, value.getFromString("5"));
      assertEquals(5, value.getFromString("100"));
   }

   @Test
   void rejectsTextThatIsNotAnInt(){
      IntConfigValue value = limited(0, 10);
      assertThrows(NumberFormatException.class, () -> value.getFromString("1.5"));
      assertThrows(NumberFormatException.class, () -> value.getFromString("abc"));
      assertThrows(NumberFormatException.class, () -> value.getFromString(""));
      assertThrows(NumberFormatException.class, () -> value.getFromString(" 5"));
      // Overflow is a parse error, not a clamp to the max
      assertThrows(NumberFormatException.class, () -> value.getFromString("2147483648"));
   }

   @Test
   void argumentTypeEnforcesLimits() throws CommandSyntaxException{
      IntConfigValue value = limited(0, 10);
      assertEquals(0, parseArgument(value, "0"));
      assertEquals(7, parseArgument(value, "7"));
      assertEquals(10, parseArgument(value, "10"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "11"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "-1"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "1.5"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "abc"));
   }

   @Test
   void argumentTypeWithEqualLimitsAcceptsOnlyThatValue() throws CommandSyntaxException{
      IntConfigValue value = limited(5, 5);
      assertEquals(5, parseArgument(value, "5"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "4"));
      assertThrows(CommandSyntaxException.class, () -> parseArgument(value, "6"));
   }

   @Test
   void argumentTypeWithDefaultLimitsAcceptsTheWholeIntRange() throws CommandSyntaxException{
      IntConfigValue value = new IntConfigValue("count", 0);
      assertEquals(Integer.MIN_VALUE, parseArgument(value, String.valueOf(Integer.MIN_VALUE)));
      assertEquals(Integer.MAX_VALUE, parseArgument(value, String.valueOf(Integer.MAX_VALUE)));
   }

   @Test
   void argumentTypeStopsAtTheFirstNonNumber() throws CommandSyntaxException{
      StringReader reader = new StringReader("4 rest");
      assertEquals(4, limited(0, 10).getArgumentType().parse(reader));
      assertEquals(" rest", reader.getRemaining());
   }

   @Test
   void suggestsEveryValueOfASmallPositiveRange(){
      IntConfigValue value = limited(1, 12);
      assertEquals(12, suggest(value, "").size());
      // Brigadier drops a suggestion that equals what is already typed
      assertEquals(List.of("10", "11", "12"), suggest(value, "1"));
      assertEquals(List.of(), suggest(value, "5"));
      assertEquals(List.of(), suggest(value, "13"));
   }

   @Test
   void suggestsNothingWhenRangeStartsAtZeroOrIsLarge(){
      // Suggestions need min > 0 and fewer than 10000 values between the limits
      assertEquals(List.of(), suggest(limited(0, 10), ""));
      assertEquals(List.of(), suggest(limited(-5, 5), ""));
      assertEquals(List.of(), suggest(new IntConfigValue("count", 0), ""));
      assertEquals(10000, suggest(limited(1, 10000), "").size());
      assertEquals(List.of(), suggest(limited(1, 10001), ""));
   }

   @Test
   void equalLimitsSuggestTheOnlyValue(){
      assertEquals(List.of("5"), suggest(limited(5, 5), ""));
   }

   @Test
   void valueStringFallsBackToDefault(){
      IntConfigValue value = new IntConfigValue("count", 3);
      assertEquals("3", value.getValueString());
      value.setValue(8);
      assertEquals("8", value.getValueString());
      assertEquals("3", value.getDefaultValueString());
      value.setValue(null);
      assertEquals("3", value.getValueString());
   }

   @Test
   void valueStringRoundTrips(){
      IntConfigValue value = limited(-5, 10);
      for(int i = -5; i <= 10; i++){
         value.setValue(i);
         assertEquals(i, value.getFromString(value.getValueString()));
      }
   }
}
