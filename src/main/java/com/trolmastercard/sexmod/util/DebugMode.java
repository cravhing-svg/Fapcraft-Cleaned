package com.trolmastercard.sexmod.util;

import com.trolmastercard.sexmod.Main;
import com.trolmastercard.sexmod.entity.BaseGirlEntity;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.event.ClientChatEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * <b>Role.</b> Developer-only debug tooling, active only in a deobfuscated
 * (dev) environment — see {@link #isDeobfuscated()}. Registers client chat
 * commands ({@code set N value}, {@code get N}, {@code time}, {@code girls},
 * {@code kobs}, {@code setcumtime}, {@code resetcolor}) and prints tribe-task
 * diagnostics when a kobold is hurt. The shared dev-float array {@code DEV_FLOATS} is a
 * tuning surface for renderer constants; keep all debug logging behind the
 * deobfuscated check so obfuscated builds never touch it.
 */
public class DebugMode {
   static final int debugFlag = 60;
   public static float[] DEV_FLOATS;

   public DebugMode() {
      if (isDeobfuscated()) {
         DEV_FLOATS = new float[60];
      }
   }

   public static boolean isDeobfuscated() {
      return (Boolean)Launch.blackboard.get("fml.deobfuscatedEnvironment");
   }

   @SideOnly(Side.CLIENT)
   @SubscribeEvent
   public void onDebugSetCommand(ClientChatEvent event) {
      if (isDeobfuscated()) {
         String message = event.getOriginalMessage();
         String[] parts = message.split(" ");
         if (parts.length == 3) {
            if ("set".equalsIgnoreCase(parts[0])) {
               int index;
               float value;
               try {
                  index = Integer.parseInt(parts[1]);
                  value = Float.parseFloat(parts[2]);
                  if (DEV_FLOATS.length - 1 < index) {
                     return;
                  }
               } catch (Exception exception) {
                  return;
               }

               Minecraft.getMinecraft()
                  .player
                  .sendMessage(new TextComponentString(String.format("%sSet dev float N.%s from %s to %s", TextFormatting.GRAY, index, DEV_FLOATS[index], value)));
               DEV_FLOATS[index] = value;
               event.setCanceled(true);
            }
         }
      }
   }

   @SideOnly(Side.CLIENT)
   @SubscribeEvent
   public void onDebugGetCommand(ClientChatEvent event) {
      if (isDeobfuscated()) {
         String message = event.getOriginalMessage();
         String[] parts = message.split(" ");
         if (parts.length == 2) {
            if ("get".equalsIgnoreCase(parts[0])) {
               int index;
               try {
                  index = Integer.parseInt(parts[1]);
                  if (DEV_FLOATS.length - 1 < index) {
                     return;
                  }
               } catch (Exception exception) {
                  return;
               }

               Minecraft.getMinecraft()
                  .player
                  .sendMessage(new TextComponentString(String.format("%sdev float N.%s is %s", TextFormatting.YELLOW, index, DEV_FLOATS[index])));
               event.setCanceled(true);
            }
         }
      }
   }

   @SideOnly(Side.CLIENT)
   @SubscribeEvent
   public void onDebugTimeCommand(ClientChatEvent event) {
      if (isDeobfuscated()) {
         String command = event.getOriginalMessage().toLowerCase();
         EntityPlayerSP player = Minecraft.getMinecraft().player;
         if ("time".equals(command)) {
            player.sendMessage(new TextComponentString(String.valueOf(player.world.getTotalWorldTime())));
         }

         if ("girls".equals(command)) {
            List girls = player.world.getEntities(BaseGirlEntity.class, girl -> true);
            player.sendMessage(new TextComponentString(String.valueOf(girls.size())));

            for (BaseGirlEntity girl : (java.util.Collection<BaseGirlEntity>) (girls) ) {
               Main.LOGGER.info("{} at {} {} {} {}", girl, girl.posX, girl.posY, girl.posZ);
            }
         }

         if (command.startsWith("setcumtime ")) {
            String[] parts = command.split(" ");

            long cumTime;
            try {
               cumTime = Long.parseLong(parts[1]);
            } catch (NullPointerException exception) {
               Main.LOGGER.info("long: " + parts[1]);
               Main.LOGGER.error("could not parse the cum time", exception);
               return;
            }

            GirlSavedData.saveCumTime(player.getPersistentID(), cumTime);
            player.sendMessage(new TextComponentString("set to: " + cumTime));
         }
      }
   }

   @SideOnly(Side.CLIENT)
   void sendDebugMessage(String message) {
      Minecraft.getMinecraft().player.sendMessage(new TextComponentString(message));
   }

}
