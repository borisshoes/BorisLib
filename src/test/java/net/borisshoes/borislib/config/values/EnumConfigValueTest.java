package net.borisshoes.borislib.config.values;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.StringRepresentable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EnumConfigValueTest {

   private enum Mode implements StringRepresentable {
      FIRST_MODE("first", "First Mode"),
      SECOND_MODE("second", "Second Mode"),
      FINAL("final", "Last");

      private final String serializedName;
      private final String displayName;

      Mode(String serializedName, String displayName){
         this.serializedName = serializedName;
         this.displayName = displayName;
      }

      @Override
      public String getSerializedName(){
         return serializedName;
      }

      @Override
      public String toString(){
         return displayName;
      }
   }

   // Each constant's serialized name is the other's Java name
   private enum Crossed implements StringRepresentable {
      ALPHA("beta"),
      BETA("alpha");

      private final String serializedName;

      Crossed(String serializedName){
         this.serializedName = serializedName;
      }

      @Override
      public String getSerializedName(){
         return serializedName;
      }
   }

   @BeforeAll
   static void bootstrap(){
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private static EnumConfigValue<Mode> mode(){
      return new EnumConfigValue<>("mode", Mode.SECOND_MODE, Mode.class);
   }

   private static List<String> suggest(String remaining){
      return mode().getSuggestions(null, new SuggestionsBuilder(remaining, 0)).join().getList().stream().map(Suggestion::getText).toList();
   }

   @Test
   void parsesSerializedNamesIgnoringCase(){
      EnumConfigValue<Mode> value = mode();
      assertEquals(Mode.FIRST_MODE, value.getFromString("first"));
      assertEquals(Mode.FIRST_MODE, value.getFromString("FIRST"));
      assertEquals(Mode.FINAL, value.getFromString("Final"));
   }

   @Test
   void parsesJavaNamesAndToStringFromOlderFiles(){
      EnumConfigValue<Mode> value = mode();
      assertEquals(Mode.FIRST_MODE, value.getFromString("FIRST_MODE"));
      assertEquals(Mode.FIRST_MODE, value.getFromString("first_mode"));
      assertEquals(Mode.SECOND_MODE, value.getFromString("Second Mode"));
      assertEquals(Mode.FINAL, value.getFromString("last"));
   }

   @Test
   void serializedNameWinsOverJavaName(){
      assertEquals(Crossed.BETA, EnumConfigValue.parseEnum("alpha", Crossed.class));
      assertEquals(Crossed.ALPHA, EnumConfigValue.parseEnum("BETA", Crossed.class));
   }

   @Test
   void unknownTextFallsBackToDefault(){
      // Pins current behaviour: getFromString never returns null, so an unknown name is not reported as invalid
      EnumConfigValue<Mode> value = mode();
      assertEquals(Mode.SECOND_MODE, value.getFromString("third"));
      assertEquals(Mode.SECOND_MODE, value.getFromString(""));
      assertEquals(Mode.SECOND_MODE, value.getFromString(" first"));
   }

   @Test
   void parseEnumReturnsNullWhenNothingMatches(){
      assertNull(EnumConfigValue.parseEnum("third", Mode.class));
      assertNull(EnumConfigValue.parseEnum(null, Mode.class));
   }

   @Test
   void argumentTypeReadsAWordOrQuotedString() throws CommandSyntaxException{
      EnumConfigValue<Mode> value = mode();
      StringReader reader = new StringReader("first rest");
      assertEquals("first", value.getArgumentType().parse(reader));
      assertEquals(" rest", reader.getRemaining());
      assertEquals("Second Mode", value.getArgumentType().parse(new StringReader("\"Second Mode\"")));
   }

   @Test
   void suggestsSerializedNamesByPrefixIgnoringCase(){
      assertEquals(List.of("final", "first", "second"), suggest(""));
      assertEquals(List.of("final", "first"), suggest("f"));
      assertEquals(List.of("first"), suggest("FIR"));
      assertEquals(List.of(), suggest("FIRST_"));
   }

   @Test
   void staticSuggestionsMatchInstanceSuggestions(){
      List<String> suggestions = EnumConfigValue.getEnumSuggestions(null, new SuggestionsBuilder("", 0), Crossed.class).join().getList().stream().map(Suggestion::getText).toList();
      assertEquals(List.of("alpha", "beta"), suggestions);
   }

   @Test
   void valueStringIsTheSerializedName(){
      EnumConfigValue<Mode> value = mode();
      assertEquals("second", value.getValueString());
      value.setValue(Mode.FINAL);
      assertEquals("final", value.getValueString());
      assertEquals("second", value.getDefaultValueString());
      value.setValue(null);
      assertEquals("second", value.getValueString());
   }

   @Test
   void valueStringRoundTrips(){
      EnumConfigValue<Mode> value = mode();
      for(Mode mode : Mode.values()){
         value.setValue(mode);
         assertEquals(mode, value.getFromString(value.getValueString()));
      }
   }
}
