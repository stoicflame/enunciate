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

import org.junit.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

import java.lang.annotation.Annotation;
import java.lang.annotation.IncompleteAnnotationException;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.fail;

public class ResponseStatusCodesTest {

  @Test
  public void testCurrentConstant() {
    assertEquals(201, ResponseStatusCodes.getStatusCode(() -> HttpStatus.CREATED));
  }

  @Test
  public void testConstantsRemovedInSpring7() {
    // what javac's annotation proxy throws when the documented project uses a constant our Spring version lacks
    for (String name : ResponseStatusCodes.REMOVED_CONSTANTS.keySet()) {
      int expected = ResponseStatusCodes.REMOVED_CONSTANTS.get(name);
      assertEquals(name, expected, ResponseStatusCodes.getStatusCode(() -> {
        throw new EnumConstantNotPresentException(HttpStatus.class, name);
      }));
    }
  }

  @Test
  public void testRemovedConstantsAreReallyGone() {
    // if Spring ever brings one back, it no longer needs mapping here
    for (HttpStatus status : HttpStatus.values()) {
      assertFalse(status.name(), ResponseStatusCodes.REMOVED_CONSTANTS.containsKey(status.name()));
    }
  }

  @Test
  public void testUnknownConstantIsRethrown() {
    try {
      ResponseStatusCodes.getStatusCode(() -> {
        throw new EnumConstantNotPresentException(HttpStatus.class, "NOT_A_STATUS");
      });
      fail();
    }
    catch (EnumConstantNotPresentException e) {
      assertEquals("NOT_A_STATUS", e.constantName());
    }
  }

  @Test
  public void testValueAndCodeAlias() {
    assertEquals(404, ResponseStatusCodes.getStatusCode(responseStatus(HttpStatus.NOT_FOUND, HttpStatus.INTERNAL_SERVER_ERROR, false)));
    assertEquals(202, ResponseStatusCodes.getStatusCode(responseStatus(HttpStatus.INTERNAL_SERVER_ERROR, HttpStatus.ACCEPTED, false)));
    assertEquals(500, ResponseStatusCodes.getStatusCode(responseStatus(HttpStatus.INTERNAL_SERVER_ERROR, null, true)));
  }

  private static ResponseStatus responseStatus(HttpStatus value, HttpStatus code, boolean codeMissing) {
    return new ResponseStatus() {
      @Override
      public HttpStatus value() {
        return value;
      }

      @Override
      public HttpStatus code() {
        if (codeMissing) {
          // what an annotation compiled against Spring < 4.2 looks like
          throw new IncompleteAnnotationException(ResponseStatus.class, "code");
        }
        return code;
      }

      @Override
      public String reason() {
        return "";
      }

      @Override
      public Class<? extends Annotation> annotationType() {
        return ResponseStatus.class;
      }
    };
  }
}
