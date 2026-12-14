package net.borisshoes.borislib.config.values;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BooleanConfigValueTest {

   @BeforeAll
   static void bootstrap(){
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static List<String> suggest(BooleanConfigValue value, String remaining){
      return value.getSuggestions(null, new SuggestionsBuilder(remaining, 0)).join().getList().stream().map(Suggestion::getText).toList();
   }

   @Test
   void parsesTrueIgnoringCase(){
      BooleanConfigValue value = new BooleanConfigValue("enabled", false);
      assertTrue(value.getFromString("true"));
      assertTrue(value.getFromString("TRUE"));
      assertTrue(value.getFromString("True"));
      assertFalse(value.getFromString("false"));
   }

   @Test
   void anyOtherTextParsesAsFalse(){
      // Pins current behaviour: unrecognised text is false rather than null, so it is never reported as invalid
      BooleanConfigValue value = new BooleanConfigValue("enabled", true);
      assertFalse(value.getFromString("yes"));
      assertFalse(value.getFromString("1"));
      assertFalse(value.getFromString(""));
      assertFalse(value.getFromString("ture"));
      assertFalse(value.getFromString(null));
   }

   @Test
   void argumentTypeAcceptsOnlyTrueAndFalse() throws CommandSyntaxException{
      BooleanConfigValue value = new BooleanConfigValue("enabled", false);
      assertEquals(true, value.getArgumentType().parse(new StringReader("true")));
      assertEquals(false, value.getArgumentType().parse(new StringReader("false")));
      assertThrows(CommandSyntaxException.class, () -> value.getArgumentType().parse(new StringReader("yes")));
      assertThrows(CommandSyntaxException.class, () -> value.getArgumentType().parse(new StringReader("")));
   }

   @Test
   void suggestsMatchingOptionsIgnoringCase(){
      BooleanConfigValue value = new BooleanConfigValue("enabled", false);
      assertEquals(List.of("false", "true"), suggest(value, ""));
      assertEquals(List.of("true"), suggest(value, "t"));
      assertEquals(List.of("true"), suggest(value, "TR"));
      assertEquals(List.of("false"), suggest(value, "fal"));
      assertEquals(List.of(), suggest(value, "x"));
   }

   @Test
   void valueStringFallsBackToDefault(){
      BooleanConfigValue value = new BooleanConfigValue("enabled", true);
      assertEquals("true", value.getValueString());
      value.setValue(false);
      assertEquals("false", value.getValueString());
      assertEquals("true", value.getDefaultValueString());
      value.setValue(null);
      assertEquals("true", value.getValueString());
   }

   @Test
   void valueStringRoundTrips(){
      BooleanConfigValue value = new BooleanConfigValue("enabled", false);
      value.setValue(true);
      assertTrue(value.getFromString(value.getValueString()));
      value.setValue(false);
      assertFalse(value.getFromString(value.getValueString()));
   }
}
