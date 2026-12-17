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

import com.google.protobuf.Any;
import com.linecorp.armeria.common.grpc.GrpcJsonMarshaller;
import com.soulfiremc.grpc.generated.BotTaskServiceGrpc;
import com.soulfiremc.grpc.generated.GoToTask;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class TaskAnyTypesTest {
  @Test
  void everyTaskMessageHasAGeneratedClass() {
    var classes = TaskAnyTypes.messageClasses();
    assertTrue(classes.contains(GoToTask.class));
    assertEquals(GoToTask.getDescriptor().getFile().getMessageTypes().size(), classes.size());
  }

  @Test
  void restJsonCanCarryAGoToTaskInAnAny() throws Exception {
    var marshaller = RPCServer.jsonMarshaller(BotTaskServiceGrpc.getServiceDescriptor());
    var json = """
      {"instanceId":"6eb70192-4bd6-48a7-be90-0c7ec3e15572","botId":"1ab365e7-a5bf-3376-97df-dd0a1af3378c",
       "input":{"@type":"type.googleapis.com/soulfire.v1.GoToTask",
                "goal":{"block":{"position":{"x":26,"y":85,"z":-46},"radius":1}}}}
      """;
    var request = marshaller.deserializeMessage(
      BotTaskServiceGrpc.getStartBotTaskMethod().getRequestMarshaller(), new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));

    Any input = request.getInput();
    var goTo = input.unpack(GoToTask.class);
    assertEquals(26, goTo.getGoal().getBlock().getPosition().getX());
    assertEquals(-46, goTo.getGoal().getBlock().getPosition().getZ());
  }

  @Test
  void defaultMarshallerIsTheReasonForTheFix() {
    var plain = GrpcJsonMarshaller.of(BotTaskServiceGrpc.getServiceDescriptor());
    var json = "{\"input\":{\"@type\":\"type.googleapis.com/soulfire.v1.GoToTask\"}}";
    var error = org.junit.jupiter.api.Assertions.assertThrows(Exception.class, () -> plain.deserializeMessage(
      BotTaskServiceGrpc.getStartBotTaskMethod().getRequestMarshaller(), new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8))));
    assertTrue(String.valueOf(error.getMessage()).contains("Cannot find type"), error.toString());
  }
}
