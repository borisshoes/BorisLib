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

class StringConfigValueTest {

   @BeforeAll
   static void bootstrap(){
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static List<String> suggest(StringConfigValue value, String remaining){
      return value.getSuggestions(null, new SuggestionsBuilder(remaining, 0)).join().getList().stream().map(Suggestion::getText).toList();
   }

   @Test
   void nullOptionsSuggestNothing(){
      assertEquals(List.of(), suggest(new StringConfigValue("greeting", "hello", (String[]) null), ""));
   }

   @Test
   void parsesTextUnchanged(){
      StringConfigValue value = new StringConfigValue("greeting", "hello");
      assertEquals("hi there", value.getFromString("hi there"));
      assertEquals("", value.getFromString(""));
      assertEquals("  padded ", value.getFromString("  padded "));
      assertEquals("a=b", value.getFromString("a=b"));
   }

   @Test
   void argumentTypeTakesTheRestOfTheInput() throws CommandSyntaxException{
      StringReader reader = new StringReader("two words \"quoted\" here");
      assertEquals("two words \"quoted\" here", new StringConfigValue("greeting", "hello").getArgumentType().parse(reader));
      assertFalse(reader.canRead());
   }

   @Test
   void suggestsOptionsByPrefixIgnoringCase(){
      StringConfigValue value = new StringConfigValue("color", "red", "red", "Green", "blue", "black");
      assertEquals(List.of("black", "blue", "Green", "red"), suggest(value, ""));
      assertEquals(List.of("black", "blue"), suggest(value, "b"));
      assertEquals(List.of("black", "blue"), suggest(value, "B"));
      assertEquals(List.of("Green"), suggest(value, "gr"));
      assertEquals(List.of(), suggest(value, "purple"));
   }

   @Test
   void suggestsNothingWithoutOptions(){
      assertEquals(List.of(), suggest(new StringConfigValue("greeting", "hello"), ""));
   }

   @Test
   void valueStringFallsBackToDefault(){
      StringConfigValue value = new StringConfigValue("greeting", "hello");
      assertEquals("hello", value.getValueString());
      value.setValue("bye");
      assertEquals("bye", value.getValueString());
      assertEquals("hello", value.getDefaultValueString());
      value.setValue(null);
      assertEquals("hello", value.getValueString());
   }

   @Test
   void valueStringRoundTrips(){
      StringConfigValue value = new StringConfigValue("greeting", "hello");
      value.setValue("Welcome, %s!");
      assertEquals("Welcome, %s!", value.getFromString(value.getValueString()));
   }
}
