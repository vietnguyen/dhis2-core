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
package org.hisp.dhis.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.hisp.dhis.category.CategoryOptionCombo;
import org.hisp.dhis.dataelement.DataElement;
import org.hisp.dhis.dataelement.DataElementOperand;
import org.junit.jupiter.api.Test;

class DataDimensionItemTest {

  @Test
  void testDataElementOperandIsReturnedAsSet() {
    DataElementOperand operand = new DataElementOperand(dataElement("deA"));
    DataDimensionItem item = new DataDimensionItem();

    item.setDataElementOperand(operand);

    assertSame(operand, item.getDataElementOperand());
    assertSame(operand, item.getDimensionalItemObject());
    assertEquals(DataDimensionItemType.DATA_ELEMENT_OPERAND, item.getDataDimensionItemType());
  }

  @Test
  void testSettingNullDataElementOperandClearsIt() {
    DataDimensionItem item = DataDimensionItem.create(new DataElementOperand(dataElement("deA")));

    item.setDataElementOperand(null);

    assertNull(item.getDataElementOperand());
    assertNull(item.getDimensionalItemObject());
    assertNull(item.getDataDimensionItemType());
  }

  @Test
  void testItemsAreEqualWhenTheirOperandsAre() {
    DataElement dataElement = dataElement("deA");
    CategoryOptionCombo optionCombo = new CategoryOptionCombo();
    optionCombo.setUid("cocA");
    DataDimensionItem item = DataDimensionItem.create(new DataElementOperand(dataElement));
    DataDimensionItem same = DataDimensionItem.create(new DataElementOperand(dataElement));
    DataDimensionItem other =
        DataDimensionItem.create(new DataElementOperand(dataElement, optionCombo));

    assertEquals(item, same);
    assertEquals(item.hashCode(), same.hashCode());
    assertNotEquals(item, other);
  }

  @Test
  void testToStringPrintsIdAndItemType() {
    DataDimensionItem item = DataDimensionItem.create(dataElement("deA"));
    item.setId(42);

    assertEquals("DataDimensionItem{id=42, dataDimensionItemType=DATA_ELEMENT}", item.toString());
  }

  private static DataElement dataElement(String uid) {
    DataElement dataElement = new DataElement();
    dataElement.setUid(uid);
    return dataElement;
  }
}
