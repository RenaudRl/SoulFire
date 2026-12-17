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

import com.google.protobuf.Message;
import com.soulfiremc.grpc.generated.GoToTask;

import java.util.ArrayList;
import java.util.List;

/// The generated classes of every top-level message of task.proto: the types a google.protobuf.Any
/// carries as a task input or result, which a JSON marshaller must know to read or write "@type".
final class TaskAnyTypes {
  private TaskAnyTypes() {
  }

  static List<Class<? extends Message>> messageClasses() {
    var file = GoToTask.getDescriptor().getFile();
    var javaPackage = GoToTask.class.getPackageName();
    var classes = new ArrayList<Class<? extends Message>>();
    for (var type : file.getMessageTypes()) {
      try {
        classes.add(Class.forName(javaPackage + "." + type.getName()).asSubclass(Message.class));
      } catch (ClassNotFoundException e) {
        throw new IllegalStateException("No generated class for task message " + type.getFullName(), e);
      }
    }

    return classes;
  }
}
