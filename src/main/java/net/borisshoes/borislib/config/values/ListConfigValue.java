package net.borisshoes.borislib.config.values;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.borisshoes.borislib.config.ConfigValue;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

public class ListConfigValue<G, T extends ConfigValue<G>> extends ConfigValue<List<G>> {
   protected final List<G> defaultValue;
   private final T configType;
   
   public ListConfigValue(@NotNull String name, List<G> defaultValue, T configType){
      super(name, defaultValue);
      this.defaultValue = defaultValue;
      this.configType = configType;
   }
   
   /**
    * Parses a list separated by commas or whitespace, optionally in brackets. String lists are separated by commas
    * only, so an element may contain spaces (but not commas).
    *
    * @return the parsed list, or {@code null} if any element is invalid
    */
   @Override
   public List<G> getFromString(String value){
      try{
         value = value.trim();
         if(value.startsWith("[") && value.endsWith("]")){
            value = value.substring(1, value.length() - 1).trim();
         }
         ArrayList<G> list = new ArrayList<>();
         if(value.isEmpty()){
            return list;
         }
         
         String[] tokens = configType instanceof StringConfigValue ? value.split(",") : value.split("[,\\s]+");
         for(String token : tokens){
            String element = token.trim();
            // A trailing comma leaves an empty element, which is ignored as before
            if(element.isEmpty()) continue;
            G parsedValue = configType.getFromString(element);
            if(parsedValue == null) return null;
            list.add(parsedValue);
         }
         
         return list;
      }catch(Exception e){
         return null;
      }
   }
   
   @Override
   public ArgumentType<?> getArgumentType(){
      return StringArgument.greedyString();
   }
   
   @Override
   public List<G> parseArgumentValue(CommandContext<CommandSourceStack> ctx){
      String str = StringArgument.getString(ctx, name);
      List<G> parsed = getFromString(str);
      if(parsed == null) ctx.getSource().sendFailure(Component.translatable("argument.enum.invalid", str));
      return parsed;
   }
   
   @Override
   public CompletableFuture<Suggestions> getSuggestions(CommandContext<? extends SuggestionContext> ctx, SuggestionsBuilder builder){
      return builder.buildFuture();
   }
   
   @Override
   public String getValueString(){
      List<G> v = this.value != null ? this.value : this.defaultValue;
      // Enums are written as their serialized names, which is what the element type parses back
      return v.stream().map(e -> e instanceof StringRepresentable representable ? representable.getSerializedName() : String.valueOf(e)).collect(Collectors.joining(", "));
   }
}