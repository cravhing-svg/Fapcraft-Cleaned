package com.trolmastercard.sexmod.util;

import com.trolmastercard.sexmod.PositionData;
import com.trolmastercard.sexmod.block.SexFireBlock;
import com.trolmastercard.sexmod.client.GirlCameraHelper;
import com.trolmastercard.sexmod.client.gui.BeeScreen;
import com.trolmastercard.sexmod.client.gui.ClothingScreen;
import com.trolmastercard.sexmod.client.gui.GenderSwapScreen;
import com.trolmastercard.sexmod.client.gui.HornyMeterHud;
import com.trolmastercard.sexmod.entity.KoboldEggProjectileEntity;
import com.trolmastercard.sexmod.entity.ai.GirlFollowGoal;
import com.trolmastercard.sexmod.item.NpcEditorWandItem;
import com.trolmastercard.sexmod.item.WinchesterItem;
import com.trolmastercard.sexmod.potion.HornyPotion;
import com.trolmastercard.sexmod.worldgen.ConfigWorldGenHandler;
import java.io.File;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * Central Forge event registration hub (entity spawn, ticks, interactions).
 * RegisterB(true/false) sets up the event bus subscriptions; the mod's
 * handlers (HandlePlayerMovement, GirlCameraHelper, HornyMeterHud,
 * GirlSavedData, PlayerIds, ...) are registered here.
 */
public class ForgeEventHandler {
   public static void registerAll(boolean showDebug) {
      if (showDebug) {
         // client-only reskin manager (lazy pack import + reload persistence)
         MinecraftForge.EVENT_BUS.register(com.trolmastercard.sexmod.reskin.ReskinManager.INSTANCE);
      }
      MinecraftForge.EVENT_BUS.register(new GirlCombatProtection());
      MinecraftForge.EVENT_BUS.register(new LivingDeathHandler());
      MinecraftForge.EVENT_BUS.register(new PlayerIds());
      MinecraftForge.EVENT_BUS.register(new HornyPotion());
      MinecraftForge.EVENT_BUS.register(new DamageCalculation());
      MinecraftForge.EVENT_BUS.register(new KoboldEggProjectileEntity.EnderTeleportHandler());
      MinecraftForge.EVENT_BUS.register(new GirlFollowGoal.DownedGirlEvents());
      MinecraftForge.EVENT_BUS.register(NpcEditorWandItem.EDITOR_WAND);
      MinecraftForge.EVENT_BUS.register(new PlayerGirlEvents());
      MinecraftForge.EVENT_BUS.register(new GirlBedInteraction());
      MinecraftForge.EVENT_BUS.register(SexFireBlock.FIRE);
      MinecraftForge.EVENT_BUS.register(new DebugMode());
      MinecraftForge.EVENT_BUS.register(new GirlSavedData());
      MinecraftForge.EVENT_BUS.register(WinchesterItem.WINCHESTER_ITEM);
      MinecraftForge.EVENT_BUS.register(new GirlWorldData());
      MinecraftForge.EVENT_BUS.register(ConfigWorldGenHandler.getInstance());
      MinecraftForge.EVENT_BUS.register(new NameTagInteractHandler());
      if (showDebug) {
         registerDebugWindow();
      }
   }

   @SideOnly(Side.CLIENT)
   static void registerDebugWindow() {
      if (shouldShowDebugWindow()) {
         MinecraftForge.EVENT_BUS.register(new DebugWindow());
      } else {
         DebugWindow2.isVisible = false;
      }

      MinecraftForge.EVENT_BUS.register(new HornyMeterHud());
      MinecraftForge.EVENT_BUS.register(new BeeScreen());
      MinecraftForge.EVENT_BUS.register(new HandlePlayerMovement());
      MinecraftForge.EVENT_BUS.register(new PositionData());
      MinecraftForge.EVENT_BUS.register(new GuiOpenHandler());
      MinecraftForge.EVENT_BUS.register(new InHandMapRenderer());
      MinecraftForge.EVENT_BUS.register(new GirlCameraHelper());
      MinecraftForge.EVENT_BUS.register(new com.trolmastercard.sexmod.client.SexSceneKeyHandler());
      MinecraftForge.EVENT_BUS.register(new GenderSwapScreen());
      MinecraftForge.EVENT_BUS.register(new DeprecatedCheckForUpdates());
      MinecraftForge.EVENT_BUS.register(new ClothingScreen.KeyAndScrollHandler());
      MinecraftForge.EVENT_BUS.register(new ServerWhitelistManager.ChatHandler());
   }

   static boolean shouldShowDebugWindow() {
      File dontAskAgainFile = new File("sexmod/dontAskAgain");
      dontAskAgainFile.getParentFile().mkdirs();
      return !dontAskAgainFile.exists();
   }

}
