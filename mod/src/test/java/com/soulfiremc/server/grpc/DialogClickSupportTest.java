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
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.NoticeDialog;
import net.minecraft.server.dialog.action.Action;
import net.minecraft.server.dialog.action.CustomAll;
import net.minecraft.server.dialog.body.DialogBody;
import net.minecraft.server.dialog.body.PlainMessage;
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

  @Test
  void dialogWithoutCustomClicksYieldsNone() {
    var notice = new NoticeDialog(
      common(true, List.of(new PlainMessage(Component.literal("plain"), 200))), button("ok", Optional.empty()));
    assertTrue(DialogClickSupport.customClicks(notice).isEmpty());
  }
}
