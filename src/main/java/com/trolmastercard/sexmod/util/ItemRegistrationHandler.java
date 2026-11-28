package com.trolmastercard.sexmod.util;

import com.trolmastercard.sexmod.block.SexFireBlock;
import com.trolmastercard.sexmod.item.NpcEditorWandItem;
import com.trolmastercard.sexmod.potion.HornyPotion;

/**
 * Registers the mod's items (girl wand, dragon staff, tribe egg, ...).
 */
public class ItemRegistrationHandler {
   public static void registerAll() {
      HornyPotion.register();
      NpcEditorWandItem.register();
      SexFireBlock.register();
   }
}
