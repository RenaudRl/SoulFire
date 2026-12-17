/*
 * SoulFire
 * Copyright (C) 2026  AlexProgrammerDE
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.soulfiremc.server.grpc;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ScreenClickSupportTest {
  @Test
  void findsTheSlotClickOfEveryContainerScreen() {
    var method = ScreenClickSupport.findSlotClicked();
    assertEquals(AbstractContainerScreen.class, method.getDeclaringClass());
    assertArrayEquals(new Class<?>[]{Slot.class, int.class, int.class, ContainerInput.class}, method.getParameterTypes());
  }

  @Test
  void findsTheTabSelectionOfTheCreativeInventory() {
    var method = ScreenClickSupport.findSelectTab();
    assertEquals(CreativeModeInventoryScreen.class, method.getDeclaringClass());
    assertArrayEquals(new Class<?>[]{CreativeModeTab.class}, method.getParameterTypes());
    assertEquals(void.class, method.getReturnType());
  }

  @Test
  void theCreativeScreenOverridesTheSlotClick() throws NoSuchMethodException {
    // the click reaches the creative handling by virtual dispatch on the method found on AbstractContainerScreen
    var override = CreativeModeInventoryScreen.class.getDeclaredMethod(ScreenClickSupport.findSlotClicked().getName(),
      Slot.class, int.class, int.class, ContainerInput.class);
    assertEquals(CreativeModeInventoryScreen.class, override.getDeclaringClass());
  }
}
