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

import com.linecorp.armeria.client.WebClient;
import com.linecorp.armeria.common.HttpRequest;
import com.linecorp.armeria.common.HttpMethod;
import com.linecorp.armeria.common.MediaType;
import com.linecorp.armeria.server.Server;
import com.linecorp.armeria.server.grpc.GrpcService;
import com.soulfiremc.grpc.generated.BotTask;
import com.soulfiremc.grpc.generated.BotTaskServiceGrpc;
import com.soulfiremc.grpc.generated.GoToTask;
import com.soulfiremc.grpc.generated.StartBotTaskRequest;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// Drives the real HTTP/JSON transcoding of Armeria (the REST gateway of RPCServer) with a GoToTask in
/// the Any of StartBotTask: the path the bots' REST scripts use.
final class TaskRestTranscodingTest {
  private static final String BODY = """
    {"instanceId":"6eb70192-4bd6-48a7-be90-0c7ec3e15572","botId":"1ab365e7-a5bf-3376-97df-dd0a1af3378c",
     "input":{"@type":"type.googleapis.com/soulfire.v1.GoToTask",
              "goal":{"block":{"position":{"x":26,"y":85,"z":-46},"radius":1}}}}
    """;
  private static final AtomicReference<StartBotTaskRequest> RECEIVED = new AtomicReference<>();
  private static Server server;

  @BeforeAll
  static void start() {
    var service = new BotTaskServiceGrpc.BotTaskServiceImplBase() {
      @Override
      public void startBotTask(StartBotTaskRequest request, StreamObserver<BotTask> responseObserver) {
        RECEIVED.set(request);
        responseObserver.onNext(BotTask.newBuilder().setInput(request.getInput()).build());
        responseObserver.onCompleted();
      }
    };
    var grpc = RPCServer.buildJsonService(GrpcService.builder().addService(service));
    server = Server.builder().http(0).service(grpc).build();
    server.start().join();
  }

  @AfterAll
  static void stop() {
    server.stop().join();
  }

  private static String post(String path) {
    var client = WebClient.of("http://127.0.0.1:" + server.activeLocalPort());
    var response = client.execute(HttpRequest.builder().method(HttpMethod.POST).path(path)
      .content(MediaType.JSON_UTF_8, BODY).build()).aggregate().join();
    assertEquals(200, response.status().code(), response.contentUtf8());
    return response.contentUtf8();
  }

  @Test
  void restRouteAcceptsAGoToTask() throws Exception {
    var answer = post("/v1/instances/6eb70192-4bd6-48a7-be90-0c7ec3e15572/bots/1ab365e7-a5bf-3376-97df-dd0a1af3378c/tasks");
    assertEquals(26, RECEIVED.get().getInput().unpack(GoToTask.class).getGoal().getBlock().getPosition().getX());
    assertEquals(true, answer.contains("soulfire.v1.GoToTask"), answer);
  }

  @Test
  void grpcJsonRouteAcceptsAGoToTask() throws Exception {
    post("/soulfire.v1.BotTaskService/StartBotTask");
    assertEquals(-46, RECEIVED.get().getInput().unpack(GoToTask.class).getGoal().getBlock().getPosition().getZ());
  }
}
