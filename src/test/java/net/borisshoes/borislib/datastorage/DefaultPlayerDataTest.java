package net.borisshoes.borislib.datastorage;

import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.level.storage.TagValueInput;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class DefaultPlayerDataTest {
   private static final UUID PLAYER = UUID.fromString("0c8f1b2a-3d4e-4f50-8a6b-7c8d9e0f1a2b");

   @BeforeAll
   static void bootstrap(){
      TestServer.bootstrap();
   }

   private static CompoundTag write(DefaultPlayerData data){
      CompoundTag tag = new CompoundTag();
      data.writeNbt(tag);
      return tag;
   }

   private static DefaultPlayerData read(CompoundTag tag){
      DefaultPlayerData data = new DefaultPlayerData(PLAYER);
      data.read(TagValueInput.create(ProblemReporter.DISCARDING, TestServer.registries(), tag));
      return data;
   }

   @Test
   void freshDataHasNoProfile(){
      DefaultPlayerData data = new DefaultPlayerData(PLAYER);
      assertEquals(PLAYER, data.getPlayerID());
      assertEquals("", data.getUsername());
      assertTrue(data.getKnownUsernames().isEmpty());
      assertNull(data.getResolvableProfile());
      assertFalse(data.hasConditionBars());
   }

   @Test
   void writesThePinnedLayout(){
      DefaultPlayerData data = new DefaultPlayerData(PLAYER);
      CompoundTag tag = write(data);
      assertEquals(PLAYER.toString(), tag.getStringOr("playerID", ""));
      assertEquals("", tag.getStringOr("username", "x"));
      assertFalse(tag.getBooleanOr("conditionBars", true));
      assertEquals(0, tag.getListOrEmpty("knownUsernames").size());
      assertFalse(tag.contains("resolvableProfile_list"));
   }

   @Test
   void fieldsRoundTrip(){
      CompoundTag tag = write(new DefaultPlayerData(PLAYER));
      tag.putString("username", "Steve");
      tag.putBoolean("conditionBars", true);
      ListTag names = new ListTag();
      names.add(StringTag.valueOf("OldName"));
      names.add(StringTag.valueOf("Steve"));
      tag.put("knownUsernames", names);

      DefaultPlayerData data = read(tag);
      assertEquals("Steve", data.getUsername());
      assertTrue(data.hasConditionBars());
      assertEquals(List.of("OldName", "Steve"), data.getKnownUsernames());
      assertEquals(tag, write(data));
   }

   @Test
   void conditionBarsSettingIsSaved(){
      DefaultPlayerData data = new DefaultPlayerData(PLAYER);
      data.setConditionBars(true);
      assertTrue(read(write(data)).hasConditionBars());
   }

   @Test
   void duplicateAndEmptyUsernamesAreDropped(){
      CompoundTag tag = write(new DefaultPlayerData(PLAYER));
      ListTag names = new ListTag();
      names.add(StringTag.valueOf("Steve"));
      names.add(StringTag.valueOf(""));
      names.add(StringTag.valueOf("Steve"));
      names.add(StringTag.valueOf("Alex"));
      tag.put("knownUsernames", names);
      assertEquals(List.of("Steve", "Alex"), read(tag).getKnownUsernames());
   }

   @Test
   void profileRoundTrips(){
      ResolvableProfile profile = ResolvableProfile.createResolved(new GameProfile(PLAYER, "Steve"));
      CompoundTag tag = write(new DefaultPlayerData(PLAYER));
      ListTag profiles = new ListTag();
      profiles.add(ResolvableProfile.CODEC.encodeStart(NbtOps.INSTANCE, profile).getOrThrow());
      tag.put("resolvableProfile_list", profiles);

      DefaultPlayerData data = read(tag);
      assertNotNull(data.getResolvableProfile());
      assertEquals(profile, data.getResolvableProfile());
      assertEquals(tag, write(data));
   }

   @Test
   void missingFieldsLoadAsDefaults(){
      DefaultPlayerData data = read(new CompoundTag());
      assertEquals("", data.getUsername());
      assertFalse(data.hasConditionBars());
      assertTrue(data.getKnownUsernames().isEmpty());
      assertNull(data.getResolvableProfile());
   }
}
