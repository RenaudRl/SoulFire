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

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.ConfirmationDialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.Input;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.NoticeDialog;
import net.minecraft.server.dialog.action.Action;
import net.minecraft.server.dialog.action.CommandTemplate;
import net.minecraft.server.dialog.action.CustomAll;
import net.minecraft.server.dialog.action.ParsedTemplate;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.PlainMessage;
import net.minecraft.server.dialog.input.BooleanInput;
import net.minecraft.server.dialog.input.NumberRangeInput;
import net.minecraft.server.dialog.input.SingleOptionInput;
import net.minecraft.server.dialog.input.TextInput;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

final class DialogClickSupportTest {
  private static final Identifier CLICK_ID = Identifier.parse("uicore:ui");

  private static CommonDialogData common(boolean canClose, List<DialogBody> body) {
    return new CommonDialogData(
      Component.literal("title"), Optional.empty(), canClose, false, DialogAction.CLOSE, body, List.of());
  }

  private static ActionButton button(String label, Optional<Action> action) {
    return new ActionButton(new CommonButtonData(Component.literal(label), 150), action);
  }

  private static Action custom(String id) {
    return new CustomAll(Identifier.parse(id), Optional.empty());
  }

  @Test
  void buttonsFollowTheDocumentedIndexOrder() {
    var yes = button("yes", Optional.of(custom("t:yes")));
    var no = button("no", Optional.empty());
    var confirmation = new ConfirmationDialog(common(true, List.of()), yes, no);
    assertEquals(List.of(yes, no), DialogClickSupport.buttons(confirmation));

    var notice = new NoticeDialog(common(true, List.of()), yes);
    assertEquals(List.of(yes), DialogClickSupport.buttons(notice));
  }

  @Test
  void actionAtResolvesAButtonToItsCustomClickEvent() {
    var multi = new MultiActionDialog(
      common(true, List.of()),
      List.of(button("a", Optional.of(custom("t:a"))), button("b", Optional.empty())),
      Optional.empty(),
      1);

    var event = DialogClickSupport.actionAt(multi, 0).flatMap(a -> a.createAction(Map.of())).orElseThrow();
    var click = assertInstanceOf(ClickEvent.Custom.class, event);
    assertEquals(Identifier.parse("t:a"), click.id());
    // Vanilla CustomAll always sends a compound, empty when the action has no additions.
    assertEquals(new CompoundTag(), click.payload().orElseThrow());

    assertTrue(DialogClickSupport.actionAt(multi, 1).isEmpty());
  }

  @Test
  void exitIndexRunsTheCancelActionOfTheFooterExitButton() {
    var multi = new MultiActionDialog(
      common(false, List.of()),
      List.of(button("a", Optional.empty())),
      Optional.of(button("exit", Optional.of(custom("uicore:exit")))),
      1);

    var action = DialogClickSupport.actionAt(multi, DialogClickSupport.EXIT_INDEX);
    assertEquals(Identifier.parse("uicore:exit"), ((CustomAll) action.orElseThrow()).id());
  }

  @Test
  void outOfRangeIndexIsRejected() {
    var notice = new NoticeDialog(common(true, List.of()), button("ok", Optional.empty()));
    assertThrows(IllegalArgumentException.class, () -> DialogClickSupport.actionAt(notice, 1));
    assertThrows(IllegalArgumentException.class, () -> DialogClickSupport.actionAt(notice, -2));
  }

  @Test
  void payloadIsParsedAsSnbtAndBlankMeansNone() {
    var tag = assertInstanceOf(CompoundTag.class, DialogClickSupport.parsePayload("{s:\"ab12\",q:3,a:7}").orElseThrow());
    assertEquals("ab12", tag.getStringOr("s", ""));
    assertEquals(3, tag.getIntOr("q", -1));
    assertEquals(7, tag.getIntOr("a", -1));

    assertTrue(DialogClickSupport.parsePayload(null).isEmpty());
    assertTrue(DialogClickSupport.parsePayload("  ").isEmpty());
    assertThrows(IllegalArgumentException.class, () -> DialogClickSupport.parsePayload("{s:"));
  }

  @Test
  void identifierMustBeNamespaced() {
    assertEquals(CLICK_ID, DialogClickSupport.parseId("uicore:ui"));
    assertThrows(IllegalArgumentException.class, () -> DialogClickSupport.parseId("Not Valid!"));
  }

  @Test
  void customClicksAreCollectedFromBodyZonesAndRoundTripThroughSnbt() {
    var payload = new CompoundTag();
    payload.putString("s", "ab12");
    payload.putInt("q", 3);
    payload.putInt("a", 7);

    var zone = Component.literal("zone")
      .withStyle(style -> style.withClickEvent(new ClickEvent.Custom(CLICK_ID, Optional.of(payload))));
    var message = Component.literal("root").append(Component.literal("nested").append(zone));
    var notice = new NoticeDialog(
      common(true, List.of(new PlainMessage(message, 200))), button("ok", Optional.empty()));

    var clicks = DialogClickSupport.customClicks(notice);
    assertEquals(1, clicks.size());
    assertEquals(CLICK_ID, clicks.getFirst().id());

    var reparsed = DialogClickSupport.parsePayload(clicks.getFirst().payload().orElseThrow().toString()).orElseThrow();
    assertEquals(payload, reparsed);
  }

  private static NoticeDialog formDialog(Action action) {
    var inputs = List.of(
      new Input("name", new TextInput(200, Component.literal("Name"), true, "initial", 32, Optional.empty())),
      new Input("solo", new BooleanInput(Component.literal("Solo"), true, "yes", "no")),
      new Input("type", new SingleOptionInput(200, List.of(
        new SingleOptionInput.Entry("solo", Optional.empty(), false),
        new SingleOptionInput.Entry("coop", Optional.empty(), false)), Component.literal("Type"), true)),
      new Input("size", new NumberRangeInput(200, Component.literal("Size"), "options.generic_value",
        new NumberRangeInput.RangeInfo(1.0F, 9.0F, Optional.of(3.0F), Optional.empty()))));
    var common = new CommonDialogData(
      Component.literal("form"), Optional.empty(), true, false, DialogAction.CLOSE, List.of(), inputs);
    return new NoticeDialog(common, button("ok", Optional.of(action)));
  }

  private static CompoundTag submit(NoticeDialog dialog, Map<String, String> overrides) {
    var values = DialogClickSupport.inputValues(dialog, overrides);
    var event = DialogClickSupport.actionAt(dialog, 0).flatMap(a -> a.createAction(values)).orElseThrow();
    return assertInstanceOf(CompoundTag.class, assertInstanceOf(ClickEvent.Custom.class, event).payload().orElseThrow());
  }

  @Test
  void inputValuesDefaultToTheInitialStateLikeTheVanillaClient() {
    var payload = submit(formDialog(custom("t:form")), Map.of());
    assertEquals("initial", payload.getStringOr("name", ""));
    assertEquals(1, payload.getByteOr("solo", (byte) -1));
    // No option is flagged initial: the vanilla client selects the first entry.
    assertEquals("solo", payload.getStringOr("type", ""));
    assertEquals(3.0F, payload.getFloatOr("size", -1.0F));
  }

  @Test
  void inputValuesAreOverriddenByKey() {
    var payload = submit(formDialog(custom("t:form")),
      Map.of("name", "Alpha", "solo", "false", "type", "coop", "size", "7.5"));
    assertEquals("Alpha", payload.getStringOr("name", ""));
    assertEquals(0, payload.getByteOr("solo", (byte) -1));
    assertEquals("coop", payload.getStringOr("type", ""));
    assertEquals(7.5F, payload.getFloatOr("size", -1.0F));
  }

  @Test
  void commandTemplatesSubstituteTheTemplateForm() {
    var template = new CommandTemplate(ParsedTemplate.CODEC.parse(
      com.mojang.serialization.JsonOps.INSTANCE,
      new com.google.gson.JsonPrimitive("say $(name) $(solo) $(size)")).getOrThrow());
    var dialog = formDialog(template);
    var values = DialogClickSupport.inputValues(dialog, Map.of("name", "Alpha", "solo", "false"));
    var event = DialogClickSupport.actionAt(dialog, 0).flatMap(a -> a.createAction(values)).orElseThrow();
    assertEquals("say Alpha no 3", assertInstanceOf(ClickEvent.RunCommand.class, event).command());
  }

  @Test
  void invalidInputValuesAreRejected() {
    var dialog = formDialog(custom("t:form"));
    assertThrows(IllegalArgumentException.class, () -> DialogClickSupport.inputValues(dialog, Map.of("nope", "x")));
    assertThrows(IllegalArgumentException.class, () -> DialogClickSupport.inputValues(dialog, Map.of("solo", "maybe")));
    assertThrows(IllegalArgumentException.class, () -> DialogClickSupport.inputValues(dialog, Map.of("type", "duo")));
    assertThrows(IllegalArgumentException.class, () -> DialogClickSupport.inputValues(dialog, Map.of("size", "big")));
  }

  @Test
  void customClickZonesCarryTheirOwnTextWithoutSiblings() {
    var payload = new CompoundTag();
    payload.putInt("a", 4);
    var zone = Component.literal("Play this profile")
      .withStyle(style -> style.withClickEvent(new ClickEvent.Custom(CLICK_ID, Optional.of(payload))))
      .append(Component.literal(" (sibling)"));
    var notice = new NoticeDialog(
      common(true, List.of(new PlainMessage(Component.literal("root").append(zone), 200))), button("ok", Optional.empty()));

    var zones = DialogClickSupport.customClickZones(notice);
    // A sibling only inherits the style when drawn: its own style carries no click, so it is not a zone.
    assertEquals(List.of("Play this profile"), zones.stream().map(DialogClickSupport.CustomClickZone::text).toList());
    assertEquals(payload, zones.getFirst().click().payload().orElseThrow());
  }

  @Test
  void dialogWithoutCustomClicksYieldsNone() {
    var notice = new NoticeDialog(
      common(true, List.of(new PlainMessage(Component.literal("plain"), 200))), button("ok", Optional.empty()));
    assertTrue(DialogClickSupport.customClicks(notice).isEmpty());
  }
}
