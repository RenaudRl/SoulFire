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

import com.soulfiremc.test.utils.TestBootstrap;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class CreativeStackSupportTest {
  private static HolderLookup.Provider registries;

  @BeforeAll
  static void bootstrapMinecraft() {
    TestBootstrap.bootstrapForTest();
    registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    // In game the client binds the default item components once the server registries are loaded. The full
    // initializers need data-driven registries (damage type tags) a unit test does not have: bind a minimal
    // default map for the items these tests use.
    for (var item : new Item[]{Items.STONE, Items.SHULKER_BOX, Items.DIAMOND}) {
      var holder = item.builtInRegistryHolder();
      if (!holder.areComponentsBound()) {
        holder.bindComponents(DataComponentMap.builder()
          .set(DataComponents.MAX_STACK_SIZE, item == Items.SHULKER_BOX ? 1 : 64)
          .build());
      }
    }
  }

  @Test
  void parsesAPlainStack() {
    var stack = CreativeStackSupport.parse("{id:\"minecraft:stone\",count:12}", registries, 0);

    assertEquals(Items.STONE, stack.getItem());
    assertEquals(12, stack.getCount());
  }

  @Test
  void keepsAnOversizedCountTheCodecWouldRefuse() {
    var fromSnbt = CreativeStackSupport.parse("{id:\"minecraft:stone\",count:200}", registries, 0);
    var fromOverride = CreativeStackSupport.parse("{id:\"minecraft:stone\"}", registries, 1000);

    assertEquals(200, fromSnbt.getCount());
    assertEquals(1000, fromOverride.getCount());
  }

  @Test
  void keepsComponentsSuchAsANameAndShulkerContents() {
    var stack = CreativeStackSupport.parse(
      "{id:\"minecraft:shulker_box\",components:{\"minecraft:custom_name\":\"crate\","
        + "\"minecraft:container\":[{slot:0,item:{id:\"minecraft:diamond\",count:64}}]}}",
      registries, 0);

    assertEquals(Items.SHULKER_BOX, stack.getItem());
    assertEquals("crate", stack.getHoverName().getString());
    var contents = stack.get(DataComponents.CONTAINER);
    assertNotNull(contents);
    assertTrue(contents.nonEmptyItemCopyStream().anyMatch(item -> item.is(Items.DIAMOND) && item.getCount() == 64));
  }

  @Test
  void rejectsInvalidSnbtAndUnknownItems() {
    assertThrows(IllegalArgumentException.class, () -> CreativeStackSupport.parse("{id:", registries, 0));
    assertThrows(IllegalArgumentException.class, () -> CreativeStackSupport.parse("\"stone\"", registries, 0));
    assertThrows(IllegalArgumentException.class,
      () -> CreativeStackSupport.parse("{id:\"minecraft:not_an_item\"}", registries, 0));
  }
}
