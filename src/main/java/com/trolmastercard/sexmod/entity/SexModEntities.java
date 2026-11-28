package com.trolmastercard.sexmod.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Biomes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import com.trolmastercard.sexmod.Main;

/**
 * <b>Role.</b> One-shot entity registration for the whole mod: every NPC,
 * player-form, egg/projectile and filler entity plus the natural spawn rules
 * (slimes in swamps, bees in forests, pyrocinical/Manglelie in the Nether).
 * Entity ids come from {@link NpcType}; the id literals here for the
 * non-NpcType entities (kobold_egg, custom_model, friendly_slime, luna_hook,
 * energy_ball, pyrocinical) must never collide with each other.
 * <p>
 * <b>Pitfalls.</b> Registration order is irrelevant to Forge but the ids
 * must stay stable across versions (they are stored in the world/entities).
 * Player-form entities register with {@code sendVelocityUpdates = false};
 * spawn-able entities use a 50-block tracking range and egg colors.
 */
public class SexModEntities {
   public static void registerEntities() {
      registerSpawnEntity("jenny", JennyEntity.class, NpcType.JENNY.npcID, 3286592, 12655237);
      registerSpawnEntity("ellie", EllieEntity.class, NpcType.ELLIE.npcID, 1447446, 9961472);
      registerEggEntity("custom_model", SexSceneEntity.class, 6281823);
      registerEntity("player_jenny", JennyPlayerEntity.class, NpcType.JENNY.playerID);
      registerEntity("player_ellie", ElliePlayerEntity.class, NpcType.ELLIE.playerID);
   }

   private static void registerEntity(String name, Class<? extends Entity> entityClass, int id) {
      EntityRegistry.registerModEntity(new ResourceLocation("sexmod:" + name), entityClass, name, id, Main.instance, 100, 1, false);
   }

   private static void registerSpawnEntity(String name, Class<? extends Entity> entityClass, int id, int eggColor1, int eggColor2) {
      EntityRegistry.registerModEntity(new ResourceLocation("sexmod:" + name), entityClass, name, id, Main.instance, 50, 1, true, eggColor1, eggColor2);
   }

   private static void registerEggEntity(String name, Class<? extends Entity> entityClass, int id) {
      EntityRegistry.registerModEntity(new ResourceLocation("sexmod:" + name), entityClass, name, id, Main.instance, 50, 1, true);
   }
}
