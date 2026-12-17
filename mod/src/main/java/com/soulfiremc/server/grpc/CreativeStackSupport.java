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

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.item.ItemStack;

/// Pure helpers behind the creative slot route: turns an SNBT item stack into the stack a
/// creative client would send (no network, no bot state).
final class CreativeStackSupport {
  private CreativeStackSupport() {}

  /// Parses a full item stack written as SNBT (`{id:"minecraft:stone",count:3,components:{...}}`).
  ///
  /// The vanilla codec caps `count` at 99, but a modified client can send any count: the SNBT
  /// count (or [countOverride] when above zero) is therefore applied after decoding, unchecked.
  ///
  /// @throws IllegalArgumentException when [snbt] is not valid SNBT or not a valid item stack
  static ItemStack parse(String snbt, HolderLookup.Provider registries, int countOverride) {
    CompoundTag root;
    try {
      var tag = TagParser.create(NbtOps.INSTANCE).parseFully(snbt);
      if (!(tag instanceof CompoundTag compound)) {
        throw new IllegalArgumentException("Item SNBT must be a compound, got " + tag.getType().getName());
      }
      root = compound.copy();
    } catch (CommandSyntaxException e) {
      throw new IllegalArgumentException("Item is not valid SNBT: " + e.getMessage(), e);
    }

    var count = countOverride > 0 ? countOverride : root.getIntOr("count", 1);
    if (count < 1) {
      throw new IllegalArgumentException("Item count must be at least one, got " + count);
    }
    root.putInt("count", 1);

    var ops = registries.createSerializationContext(NbtOps.INSTANCE);
    var stack = ItemStack.CODEC.parse(ops, root)
      .getOrThrow(message -> new IllegalArgumentException("Item SNBT is not a valid item stack: " + message));
    stack.setCount(count);
    return stack;
  }
}
