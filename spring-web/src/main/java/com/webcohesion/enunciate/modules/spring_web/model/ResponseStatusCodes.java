/**
 * Copyright © 2006-2016 Web Cohesion (info@webcohesion.com)
 * <p>
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * <p>
 * http://www.apache.org/licenses/LICENSE-2.0
 * <p>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.webcohesion.enunciate.modules.spring_web.model;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.lang.annotation.IncompleteAnnotationException;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Reads the status code of a {@link ResponseStatus} on the code being documented.
 * <p>
 * The annotation's {@link HttpStatus} value is resolved against the Spring version Enunciate is built with, not the
 * one the documented project uses. Spring 7 removed some long-deprecated constants that projects on older Spring
 * versions may still use, which would surface here as an {@link EnumConstantNotPresentException}; those are mapped
 * to their status codes by name instead.
 *
 * @author Ryan Heaton
 */
public final class ResponseStatusCodes {

  /**
   * HttpStatus constants that existed in Spring 4.x-6.x but were removed in Spring 7, by name.
   */
  static final Map<String, Integer> REMOVED_CONSTANTS = Map.of(
    "CHECKPOINT", 103,
    "MOVED_TEMPORARILY", 302,
    "USE_PROXY", 305,
    "REQUEST_ENTITY_TOO_LARGE", 413,
    "REQUEST_URI_TOO_LONG", 414,
    "INSUFFICIENT_SPACE_ON_RESOURCE", 419,
    "METHOD_FAILURE", 420,
    "DESTINATION_LOCKED", 421
  );

  private ResponseStatusCodes() {
  }

  /**
   * The status code declared by the given annotation, honoring both its {@code value} and its {@code code} alias.
   *
   * @param responseStatus The annotation.
   * @return The status code.
   */
  public static int getStatusCode(ResponseStatus responseStatus) {
    int code = getStatusCode(responseStatus::value);
    if (code == HttpStatus.INTERNAL_SERVER_ERROR.value()) {
      try {
        code = getStatusCode(responseStatus::code);
      }
      catch (IncompleteAnnotationException e) {
        //fall through; 'responseStatus.code' was added in 4.2.
      }
    }
    return code;
  }

  static int getStatusCode(Supplier<HttpStatus> status) {
    try {
      return status.get().value();
    }
    catch (EnumConstantNotPresentException e) {
      Integer code = REMOVED_CONSTANTS.get(e.constantName());
      if (code == null) {
        throw e;
      }
      return code;
    }
  }
}
