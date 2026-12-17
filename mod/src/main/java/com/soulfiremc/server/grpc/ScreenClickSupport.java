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

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import org.jspecify.annotations.Nullable;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Arrays;

/// Clicks a slot the way the vanilla client's mouse and keys do: through the open screen's `slotClicked`. For most
/// screens that is the same container click packet as `MultiPlayerGameMode.handleContainerInput`; the creative inventory
/// instead changes its menu on the client and sends `set_creative_mode_slot` / creative drop packets, never a container
/// click. Both methods are found by their signature, not their name.
public final class ScreenClickSupport {
  private static final Method SLOT_CLICKED = findSlotClicked();
  private static final Method SELECT_TAB = findSelectTab();

  private ScreenClickSupport() {
  }

  static Method findSlotClicked() {
    var found = Arrays.stream(AbstractContainerScreen.class.getDeclaredMethods())
      .filter(m -> m.getReturnType() == void.class
        && Arrays.equals(m.getParameterTypes(), new Class<?>[]{Slot.class, int.class, int.class, ContainerInput.class}))
      .toList();
    if (found.size() != 1) {
      throw new IllegalStateException("AbstractContainerScreen: expected one slotClicked(Slot,int,int,ContainerInput), found " + found);
    }
    var method = found.getFirst();
    method.setAccessible(true);
    return method;
  }

  static Method findSelectTab() {
    var found = Arrays.stream(CreativeModeInventoryScreen.class.getDeclaredMethods())
      .filter(m -> m.getReturnType() == void.class
        && Arrays.equals(m.getParameterTypes(), new Class<?>[]{CreativeModeTab.class}))
      .toList();
    if (found.size() != 1) {
      throw new IllegalStateException("CreativeModeInventoryScreen: expected one selectTab(CreativeModeTab), found " + found);
    }
    var method = found.getFirst();
    method.setAccessible(true);
    return method;
  }

  /// The slot of the screen's menu at `slotId`, or null outside the menu (-999 is a click outside the window).
  static @Nullable Slot slotAt(AbstractContainerScreen<?> screen, int slotId) {
    var slots = screen.getMenu().slots;
    return slotId >= 0 && slotId < slots.size() ? slots.get(slotId) : null;
  }

  /// Clicks `slotId` of the open screen (in the creative inventory tab the slot numbers are those of the player inventory
  /// menu: 36-44 hotbar, 9-35 main, 5-8 armour, 45 offhand).
  public static void slotClicked(AbstractContainerScreen<?> screen, int slotId, int button, ContainerInput input) {
    invoke(SLOT_CLICKED, screen, slotAt(screen, slotId), slotId, button, input);
  }

  /// Selects the inventory tab when `screen` is the creative inventory; does nothing otherwise.
  public static void selectCreativeInventoryTab(@Nullable Screen screen) {
    if (!(screen instanceof CreativeModeInventoryScreen creative)) {
      return;
    }
    var inventoryTab = CreativeModeTabs.allTabs().stream()
      .filter(tab -> tab.getType() == CreativeModeTab.Type.INVENTORY)
      .findFirst()
      .orElseThrow(() -> new IllegalStateException("no creative inventory tab"));
    invoke(SELECT_TAB, creative, inventoryTab);
  }

  private static void invoke(Method method, Object target, Object... args) {
    try {
      method.invoke(target, args);
    } catch (IllegalAccessException e) {
      throw new IllegalStateException(e);
    } catch (InvocationTargetException e) {
      if (e.getCause() instanceof RuntimeException runtime) {
        throw runtime;
      }
      throw new IllegalStateException(e.getCause());
    }
  }
}
