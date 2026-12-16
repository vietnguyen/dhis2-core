/*
 * Copyright (c) 2004-2026, University of Oslo
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 * list of conditions and the following disclaimer.
 *
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 * this list of conditions and the following disclaimer in the documentation
 * and/or other materials provided with the distribution.
 *
 * 3. Neither the name of the copyright holder nor the names of its contributors 
 * may be used to endorse or promote products derived from this software without
 * specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON
 * ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package org.hisp.dhis.programrule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ProgramRuleActionTest {

  @Test
  void testEqualsComparesUidCodeAndName() {
    ProgramRuleAction action = action("praAction01", "CODE", "Name");

    assertEquals(action, action("praAction01", "CODE", "Name"));
    assertEquals(action.hashCode(), action("praAction01", "CODE", "Name").hashCode());
    assertNotEquals(action, action("praAction02", "CODE", "Name"));
    assertNotEquals(action, action("praAction01", "OTHER", "Name"));
    assertNotEquals(action, action("praAction01", "CODE", "Other"));
  }

  @Test
  void testUnsavedActionsWithDifferentNamesAreKeptApart() {
    Set<ProgramRuleAction> actions = new HashSet<>();
    actions.add(action(null, null, "Show warning"));
    actions.add(action(null, null, "Hide field"));

    assertEquals(2, actions.size());
  }

  @Test
  void testNullTranslationsAreStoredAsEmpty() {
    ProgramRuleAction action = new ProgramRuleAction();
    action.setContent("Content");

    action.setTranslations(null);

    assertEquals(Set.of(), action.getTranslations());
    assertEquals("Content", action.getDisplayContent());
  }

  private static ProgramRuleAction action(String uid, String code, String name) {
    ProgramRuleAction action = new ProgramRuleAction();
    action.setUid(uid);
    action.setCode(code);
    action.setName(name);
    return action;
  }
}
