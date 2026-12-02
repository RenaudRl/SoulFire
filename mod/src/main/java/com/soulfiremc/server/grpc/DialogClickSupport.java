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
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.ConfirmationDialog;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.NoticeDialog;
import net.minecraft.server.dialog.action.Action;
import net.minecraft.server.dialog.body.PlainMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/// Pure helpers behind the dialog click routes of the bot gRPC service (no network, no bot state).
final class DialogClickSupport {
  /// Button index meaning "exit": Escape, or the footer exit button of a multi-action dialog.
  static final int EXIT_INDEX = -1;

  private DialogClickSupport() {}

  /// The footer buttons of a dialog in index order: notice `[action]`, confirmation `[yes, no]`,
  /// multi-action `actions`. Other dialog types expose none (their buttons open links or dialogs).
  static List<ActionButton> buttons(Dialog dialog) {
    return switch (dialog) {
      case NoticeDialog notice -> List.of(notice.action());
      case ConfirmationDialog confirmation -> List.of(confirmation.yesButton(), confirmation.noButton());
      case MultiActionDialog multi -> multi.actions();
      default -> List.of();
    };
  }

  /// The action a click on [index] triggers; empty when the button has none (it only closes the dialog).
  ///
  /// @throws IllegalArgumentException when [index] names no button of this dialog
  static Optional<Action> actionAt(Dialog dialog, int index) {
    if (index == EXIT_INDEX) {
      return dialog.onCancel();
    }

    var buttons = buttons(dialog);
    if (index < 0 || index >= buttons.size()) {
      throw new IllegalArgumentException(
        "Button index %d is out of range (dialog has %d buttons, use -1 for exit)".formatted(index, buttons.size()));
    }

    return buttons.get(index).action();
  }

  /// Parses an SNBT payload (what a `click_event` of type `custom` carries); a blank payload means none.
  ///
  /// @throws IllegalArgumentException when [snbt] is not valid SNBT
  static Optional<Tag> parsePayload(String snbt) {
    if (snbt == null || snbt.isBlank()) {
      return Optional.empty();
    }

    try {
      return Optional.of(TagParser.create(NbtOps.INSTANCE).parseFully(snbt));
    } catch (CommandSyntaxException e) {
      throw new IllegalArgumentException("Payload is not valid SNBT: " + e.getMessage(), e);
    }
  }

  /// @throws IllegalArgumentException when [id] is not a valid namespaced identifier
  static Identifier parseId(String id) {
    var parsed = Identifier.tryParse(id);
    if (parsed == null) {
      throw new IllegalArgumentException("'%s' is not a valid identifier (expected namespace:path)".formatted(id));
    }

    return parsed;
  }

  /// All `custom` click events carried by the plain-message body of a dialog: the clickable zones
  /// a server (for example UiCore) draws as text.
  static List<ClickEvent.Custom> customClicks(Dialog dialog) {
    var found = new ArrayList<ClickEvent.Custom>();
    for (var body : dialog.common().body()) {
      if (body instanceof PlainMessage message) {
        collectCustomClicks(message.contents(), found);
      }
    }

    return found;
  }

  private static void collectCustomClicks(Component component, List<ClickEvent.Custom> into) {
    if (component.getStyle().getClickEvent() instanceof ClickEvent.Custom custom) {
      into.add(custom);
    }

    if (component.getContents() instanceof TranslatableContents translatable) {
      for (var arg : translatable.getArgs()) {
        if (arg instanceof Component argComponent) {
          collectCustomClicks(argComponent, into);
        }
      }
    }

    for (var sibling : component.getSiblings()) {
      collectCustomClicks(sibling, into);
    }
  }
}
