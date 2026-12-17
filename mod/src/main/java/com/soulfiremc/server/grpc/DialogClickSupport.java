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
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.FloatTag;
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
import net.minecraft.server.dialog.input.BooleanInput;
import net.minecraft.server.dialog.input.NumberRangeInput;
import net.minecraft.server.dialog.input.SingleOptionInput;
import net.minecraft.server.dialog.input.TextInput;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
    return customClickZones(dialog).stream().map(CustomClickZone::click).toList();
  }

  /// A `custom` click found in a dialog body, with the text the component carrying it draws (its own
  /// contents, siblings excluded): the label a player reads on the zone.
  record CustomClickZone(ClickEvent.Custom click, String text) {
  }

  static List<CustomClickZone> customClickZones(Dialog dialog) {
    var found = new ArrayList<CustomClickZone>();
    for (var body : dialog.common().body()) {
      if (body instanceof PlainMessage message) {
        collectCustomClicks(message.contents(), found);
      }
    }

    return found;
  }

  /// The values the vanilla client hands to a dialog action: one getter per input of [dialog], from the
  /// input's initial state, overridden by [overrides] (input key to text). Booleans take "true"/"false",
  /// options take the entry id, number ranges take a decimal number.
  ///
  /// @throws IllegalArgumentException when an override names no input, or its value does not fit the input
  static Map<String, Action.ValueGetter> inputValues(Dialog dialog, Map<String, String> overrides) {
    var inputs = dialog.common().inputs();
    for (var key : overrides.keySet()) {
      if (inputs.stream().noneMatch(input -> input.key().equals(key))) {
        throw new IllegalArgumentException("The dialog has no input '%s'".formatted(key));
      }
    }

    var values = new LinkedHashMap<String, Action.ValueGetter>();
    for (var input : inputs) {
      var override = overrides.get(input.key());
      values.put(input.key(), switch (input.control()) {
        case TextInput text -> Action.ValueGetter.of(override != null ? override : text.initial());
        case BooleanInput bool -> booleanValue(bool, override == null ? bool.initial() : parseBoolean(input.key(), override));
        case SingleOptionInput option -> Action.ValueGetter.of(optionId(input.key(), option, override));
        case NumberRangeInput range -> numberValue(input.key(), range, override);
        default -> Action.ValueGetter.of(override != null ? override : "");
      });
    }

    return values;
  }

  private static boolean parseBoolean(String key, String value) {
    return switch (value.toLowerCase(java.util.Locale.ROOT)) {
      case "true", "1", "yes" -> true;
      case "false", "0", "no" -> false;
      default -> throw new IllegalArgumentException("Input '%s' expects true or false, got '%s'".formatted(key, value));
    };
  }

  private static Action.ValueGetter booleanValue(BooleanInput input, boolean value) {
    return new Action.ValueGetter() {
      @Override
      public String asTemplateSubstitution() {
        return value ? input.onTrue() : input.onFalse();
      }

      @Override
      public Tag asTag() {
        return ByteTag.valueOf(value);
      }
    };
  }

  private static String optionId(String key, SingleOptionInput input, String override) {
    if (override == null) {
      return input.initial().or(() -> input.entries().stream().findFirst())
        .map(SingleOptionInput.Entry::id)
        .orElse("");
    }

    if (input.entries().stream().noneMatch(entry -> entry.id().equals(override))) {
      throw new IllegalArgumentException("Input '%s' has no option '%s'".formatted(key, override));
    }

    return override;
  }

  private static Action.ValueGetter numberValue(String key, NumberRangeInput input, String override) {
    float value;
    if (override == null) {
      var range = input.rangeInfo();
      value = range.initial().orElse((range.start() + range.end()) / 2.0F);
    } else {
      try {
        value = Float.parseFloat(override);
      } catch (NumberFormatException e) {
        throw new IllegalArgumentException("Input '%s' expects a number, got '%s'".formatted(key, override), e);
      }
    }

    var text = value == (int) value ? Integer.toString((int) value) : Float.toString(value);
    return new Action.ValueGetter() {
      @Override
      public String asTemplateSubstitution() {
        return text;
      }

      @Override
      public Tag asTag() {
        return FloatTag.valueOf(value);
      }
    };
  }

  private static void collectCustomClicks(Component component, List<CustomClickZone> into) {
    if (component.getStyle().getClickEvent() instanceof ClickEvent.Custom custom) {
      into.add(new CustomClickZone(custom, component.plainCopy().getString()));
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
