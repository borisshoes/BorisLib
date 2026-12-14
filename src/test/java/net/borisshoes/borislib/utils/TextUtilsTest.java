package net.borisshoes.borislib.utils;

import com.mojang.datafixers.util.Pair;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

class TextUtilsTest {

   @BeforeAll
   static void bootstrap(){
      // Level keys and component styles touch registries
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   // The number formatters use the default locale, so pin it for the assertion and put it back afterwards
   private static String inLocale(Locale locale, Supplier<String> supplier){
      Locale previous = Locale.getDefault();
      try{
         Locale.setDefault(locale);
         return supplier.get();
      }finally{
         Locale.setDefault(previous);
      }
   }

   private static Component sibling(Component text, int index){
      return text.getSiblings().get(index);
   }

   @Test
   void formatsVanillaDimensionNames(){
      MutableComponent overworld = TextUtils.getFormattedDimName(Level.OVERWORLD);
      assertEquals("Overworld", overworld.getString());
      assertEquals(TextColor.GREEN, overworld.getStyle().getColor());
      assertEquals("The Nether", TextUtils.getFormattedDimName(Level.NETHER).getString());
      assertEquals(TextColor.RED, TextUtils.getFormattedDimName(Level.NETHER).getStyle().getColor());
      assertEquals("The End", TextUtils.getFormattedDimName(Level.END).getString());
      assertEquals(TextColor.DARK_PURPLE, TextUtils.getFormattedDimName(Level.END).getStyle().getColor());
   }

   @Test
   void formatsCustomDimensionsByIdentifier(){
      ResourceKey<Level> key = ResourceKey.create(Registries.DIMENSION, Identifier.fromNamespaceAndPath("mymod", "dungeon"));
      MutableComponent name = TextUtils.getFormattedDimName(key);
      assertEquals("mymod:dungeon", name.getString());
      assertEquals(TextColor.YELLOW, name.getStyle().getColor());
   }

   @Test
   void camelToSnakeSplitsWords(){
      assertEquals("camel_case", TextUtils.camelToSnake("camelCase"));
      assertEquals("some_longer_name", TextUtils.camelToSnake("someLongerName"));
      assertEquals("already_snake", TextUtils.camelToSnake("already_snake"));
      assertEquals("lower", TextUtils.camelToSnake("lower"));
      assertEquals("upper", TextUtils.camelToSnake("Upper"));
      assertEquals("", TextUtils.camelToSnake(""));
   }

   @Test
   void closestFormattingMatchesExactColors(){
      for(Pair<TextColor, Integer> pair : TextUtils.COLOR_MAP){
         assertEquals(pair.getFirst(), TextUtils.getClosestFormatting(pair.getSecond()));
      }
   }

   @Test
   void closestFormattingPicksNearbyColors(){
      assertEquals(TextColor.RED, TextUtils.getClosestFormatting(0xFF5050));
      assertEquals(TextColor.BLACK, TextUtils.getClosestFormatting(0x050505));
      assertEquals(TextColor.WHITE, TextUtils.getClosestFormatting(0xFAFAFA));
      assertEquals(TextColor.GOLD, TextUtils.getClosestFormatting(0xF0A010));
      assertEquals(TextColor.DARK_GREEN, TextUtils.getClosestFormatting(0x10A010));
   }

   @Test
   void closestFormattingIgnoresAlpha(){
      assertEquals(TextColor.AQUA, TextUtils.getClosestFormatting(0xFF55FFFF));
   }

   @Test
   void colorMapMatchesVanillaLegacyColors(){
      assertEquals(16, TextUtils.COLOR_MAP.size());
      for(Pair<TextColor, Integer> pair : TextUtils.COLOR_MAP){
         assertEquals(pair.getFirst().getValue(), (int) pair.getSecond());
      }
   }

   @Test
   void intToRomanConvertsStandardValues(){
      assertEquals("I", TextUtils.intToRoman(1));
      assertEquals("IV", TextUtils.intToRoman(4));
      assertEquals("IX", TextUtils.intToRoman(9));
      assertEquals("XIV", TextUtils.intToRoman(14));
      assertEquals("XL", TextUtils.intToRoman(40));
      assertEquals("XC", TextUtils.intToRoman(90));
      assertEquals("CD", TextUtils.intToRoman(400));
      assertEquals("MCMXCIV", TextUtils.intToRoman(1994));
      assertEquals("MMMCMXCIX", TextUtils.intToRoman(3999));
   }

   @Test
   void intToRomanOfNonPositiveIsEmpty(){
      assertEquals("", TextUtils.intToRoman(0));
      assertEquals("", TextUtils.intToRoman(-5));
   }

   @Test
   void readableLongAbbreviates(){
      assertEquals("0", inLocale(Locale.US, () -> TextUtils.readableLong(0)));
      assertEquals("999", inLocale(Locale.US, () -> TextUtils.readableLong(999)));
      assertEquals("1.0K", inLocale(Locale.US, () -> TextUtils.readableLong(1_000)));
      assertEquals("1.5K", inLocale(Locale.US, () -> TextUtils.readableLong(1_500)));
      assertEquals("1.2M", inLocale(Locale.US, () -> TextUtils.readableLong(1_234_567)));
      assertEquals("1.00B", inLocale(Locale.US, () -> TextUtils.readableLong(1_000_000_000)));
      assertEquals("9223372036.85B", inLocale(Locale.US, () -> TextUtils.readableLong(Long.MAX_VALUE)));
   }

   @Test
   void readableLongLeavesNegativesUnabbreviated(){
      assertEquals("-5", inLocale(Locale.US, () -> TextUtils.readableLong(-5)));
      assertEquals("-5000", inLocale(Locale.US, () -> TextUtils.readableLong(-5000)));
   }

   @Test
   void readableIntAddsSeparators(){
      assertEquals("0", inLocale(Locale.US, () -> TextUtils.readableInt(0)));
      assertEquals("999", inLocale(Locale.US, () -> TextUtils.readableInt(999)));
      assertEquals("1,234,567", inLocale(Locale.US, () -> TextUtils.readableInt(1234567)));
      assertEquals("-1,000", inLocale(Locale.US, () -> TextUtils.readableInt(-1000)));
      assertEquals("2,147,483,647", inLocale(Locale.US, () -> TextUtils.readableInt(Integer.MAX_VALUE)));
   }

   @Test
   void readableDoubleFormatsDecimals(){
      assertEquals("1,234.57", inLocale(Locale.US, () -> TextUtils.readableDouble(1234.5678)));
      assertEquals("0.50", inLocale(Locale.US, () -> TextUtils.readableDouble(0.5)));
      assertEquals("-12.00", inLocale(Locale.US, () -> TextUtils.readableDouble(-12)));
      assertEquals("1,234.5678", inLocale(Locale.US, () -> TextUtils.readableDouble(1234.5678, 4)));
      assertEquals("1,235", inLocale(Locale.US, () -> TextUtils.readableDouble(1234.5678, 0)));
      assertEquals("NaN", inLocale(Locale.US, () -> TextUtils.readableDouble(Double.NaN)));
      assertEquals("Infinity", inLocale(Locale.US, () -> TextUtils.readableDouble(Double.POSITIVE_INFINITY)));
   }

   @Test
   void removeItalicsDisablesDefaultItalicAndKeepsColor(){
      MutableComponent text = Component.literal("hi").withStyle(ChatFormatting.RED);
      MutableComponent result = TextUtils.removeItalics(text);
      assertSame(text, result);
      assertFalse(result.getStyle().isItalic());
      assertEquals(TextColor.RED, result.getStyle().getColor());
   }

   @Test
   void removeItalicsSetsDefaultsForUnstyledText(){
      MutableComponent result = TextUtils.removeItalics(Component.literal("plain"));
      // Lore defaults to dark purple, so the fallback color matches it
      Style expected = Style.EMPTY.withColor(TextColor.DARK_PURPLE).withItalic(false).withBold(false).withUnderlined(false).withObfuscated(false).withStrikethrough(false);
      assertEquals(expected, result.getStyle());
   }

   @Test
   void removeItalicsKeepsExplicitStyles(){
      MutableComponent result = TextUtils.removeItalics(Component.literal("x").withStyle(ChatFormatting.BOLD, ChatFormatting.UNDERLINE));
      assertTrue(result.getStyle().isBold());
      assertTrue(result.getStyle().isUnderlined());
      assertFalse(result.getStyle().isItalic());
   }

   @Test
   void removeItalicsOfImmutableComponentWrapsIt(){
      Component text = Component.literal("hi").withStyle(ChatFormatting.GOLD);
      MutableComponent result = TextUtils.removeItalics((Component) text);
      assertNotSame(text, result);
      assertEquals("hi", result.getString());
      assertFalse(result.getStyle().isItalic());
      assertEquals(TextColor.DARK_PURPLE, result.getStyle().getColor());
      assertEquals(TextColor.GOLD, text.getStyle().getColor());
   }

   @Test
   void parseStringAppliesColorsAndFormats(){
      MutableComponent text = TextUtils.parseString("[Hello](a)[World](clo)");
      assertEquals("HelloWorld", text.getString());
      assertEquals(2, text.getSiblings().size());
      assertEquals(TextColor.GREEN, sibling(text, 0).getStyle().getColor());
      assertFalse(sibling(text, 0).getStyle().isBold());
      Style world = sibling(text, 1).getStyle();
      assertEquals(TextColor.RED, world.getColor());
      assertTrue(world.isBold());
      assertTrue(world.isItalic());
      assertFalse(world.isUnderlined());
   }

   @Test
   void parseStringWrapsPlainTextInWhite(){
      MutableComponent text = TextUtils.parseString("before [mid](9) after");
      assertEquals("before mid after", text.getString());
      assertEquals(3, text.getSiblings().size());
      assertEquals(TextColor.WHITE, sibling(text, 0).getStyle().getColor());
      assertEquals(TextColor.BLUE, sibling(text, 1).getStyle().getColor());
      assertEquals(TextColor.WHITE, sibling(text, 2).getStyle().getColor());
   }

   @Test
   void parseStringSupportsEveryStyleFlag(){
      Style style = sibling(TextUtils.parseString("[x](klmno)"), 0).getStyle();
      assertNull(style.getColor());
      assertTrue(style.isObfuscated());
      assertTrue(style.isBold());
      assertTrue(style.isStrikethrough());
      assertTrue(style.isUnderlined());
      assertTrue(style.isItalic());
   }

   @Test
   void parseStringLeavesUnknownCodesAsText(){
      MutableComponent text = TextUtils.parseString("[x](z)");
      assertEquals("[x](z)", text.getString());
      assertEquals(TextColor.WHITE, sibling(text, 0).getStyle().getColor());
   }

   @Test
   void parseStringOfEmptyInputIsEmpty(){
      MutableComponent text = TextUtils.parseString("");
      assertEquals("", text.getString());
      assertTrue(text.getSiblings().isEmpty());
   }

   @Test
   void textToStringProducesMarkup(){
      MutableComponent text = Component.literal("")
            .append(Component.literal("Hello").withStyle(ChatFormatting.GREEN))
            .append(Component.literal("World").withStyle(ChatFormatting.RED, ChatFormatting.BOLD, ChatFormatting.ITALIC));
      assertEquals("[Hello](a)[World](col)", TextUtils.textToString(text));
   }

   @Test
   void textToStringIncludesParentContentAndInheritsItsStyle(){
      MutableComponent text = Component.literal("Root").withStyle(ChatFormatting.GOLD, ChatFormatting.UNDERLINE)
            .append(Component.literal("Child"))
            .append(Component.literal("Blue").withStyle(ChatFormatting.BLUE));
      assertEquals("[Root](6n)[Child](6n)[Blue](9n)", TextUtils.textToString(text));
   }

   @Test
   void textToStringLeavesUnknownColorsUncolored(){
      MutableComponent text = Component.literal("").append(Component.literal("odd").withColor(0x123456));
      assertEquals("[odd]()", TextUtils.textToString(text));
      assertEquals("", TextUtils.textToString(Component.literal("")));
   }

   @Test
   void markupRoundTrips(){
      List<String> inputs = List.of("[Hello](a)[World](clo)", "plain text", "[a](0)[b](1k)[c](emn)[d](f)", "x [y](4l) z");
      for(String input : inputs){
         MutableComponent parsed = TextUtils.parseString(input);
         assertEquals(parsed, TextUtils.parseString(TextUtils.textToString(parsed)), input);
      }
   }

   @Test
   void textToCodeOfEmptyComponent(){
      assertEquals("Component.literal(\"\");", TextUtils.textToCode(Component.literal("")));
   }

   @Test
   void textToCodeOfSingleComponent(){
      MutableComponent text = Component.literal("Hi").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
      assertEquals("Component.literal(\"Hi\").withStyle(ChatFormatting.RED,ChatFormatting.BOLD);", TextUtils.textToCode(text));
   }

   @Test
   void textToCodeDefaultsToWhite(){
      assertEquals("Component.literal(\"Hi\").withStyle(ChatFormatting.WHITE);", TextUtils.textToCode(Component.literal("Hi")));
   }

   @Test
   void textToCodeOfSeveralComponentsAppends(){
      MutableComponent text = Component.literal("")
            .append(Component.literal("A").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.ITALIC))
            .append(Component.literal("B").withStyle(ChatFormatting.UNDERLINE, ChatFormatting.STRIKETHROUGH, ChatFormatting.OBFUSCATED));
      String expected = "Component.literal(\"\")"
            + "\n\t.append(Component.literal(\"A\").withStyle(ChatFormatting.DARK_AQUA,ChatFormatting.ITALIC))"
            + "\n\t.append(Component.literal(\"B\").withStyle(ChatFormatting.WHITE,ChatFormatting.UNDERLINE,ChatFormatting.STRIKETHROUGH,ChatFormatting.OBFUSCATED));";
      assertEquals(expected, TextUtils.textToCode(text));
   }

   @Test
   void readableLongNeverShowsAThousandOfAUnit(){
      assertEquals("999.9K", inLocale(Locale.US, () -> TextUtils.readableLong(999_949)));
      assertEquals("1.0M", inLocale(Locale.US, () -> TextUtils.readableLong(999_950)));
      assertEquals("999.9M", inLocale(Locale.US, () -> TextUtils.readableLong(999_949_999)));
      assertEquals("1.00B", inLocale(Locale.US, () -> TextUtils.readableLong(999_999_999)));
   }

   @Test
   void parseStringKeepsPlainTextThatLooksLikeMarkup(){
      assertEquals("a](f)b", TextUtils.parseString("a](f)b").getString());
      assertEquals("x](1)y bold", TextUtils.parseString("x](1)y [bold](l)").getString());
   }

   @Test
   void removeItalicsKeepsExplicitItalic(){
      // Callers rely on this for lore lines that are meant to be italic
      MutableComponent result = TextUtils.removeItalics(Component.literal("note").withStyle(ChatFormatting.ITALIC, ChatFormatting.AQUA));
      assertTrue(result.getStyle().isItalic());
      assertEquals(TextColor.AQUA, result.getStyle().getColor());
   }

   @Test
   void uncoloredMarkupRoundTripsWithoutGainingWhite(){
      assertEquals("[x](l)", TextUtils.textToString(TextUtils.parseString("[x](l)")));
   }

   @Test
   void textToCodeKeepsSemicolonsAndEscapesTheText(){
      MutableComponent text = Component.literal("").append(Component.literal("a;b").withStyle(ChatFormatting.RED)).append(Component.literal("say \"hi\" \\o/").withStyle(ChatFormatting.BLUE));
      String expected = "Component.literal(\"\")"
            + "\n\t.append(Component.literal(\"a;b\").withStyle(ChatFormatting.RED))"
            + "\n\t.append(Component.literal(\"say \\\"hi\\\" \\\\o/\").withStyle(ChatFormatting.BLUE));";
      assertEquals(expected, TextUtils.textToCode(text));
   }
}
