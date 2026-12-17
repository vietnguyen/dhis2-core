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

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import org.hisp.dhis.category.CategoryOptionCombo;
import org.hisp.dhis.dataelement.DataElement;
import org.hisp.dhis.dataelement.DataElementOperand;

/**
 * Stores the {@link DataElementOperand} of a {@link DataDimensionItem} in the item's own row.
 *
 * <p>{@link DataElementOperand} is an entity, so it cannot be embedded directly. This component
 * wraps one operand instance and maps its data element and category option combo through property
 * access, so Hibernate reads and writes the wrapped operand itself: changes made to the operand
 * returned by {@link DataDimensionItem#getDataElementOperand()} are persisted, and a loaded item
 * returns the same operand instance on every call.
 */
@Embeddable
@Access(AccessType.PROPERTY)
class DataElementOperandComponent {
  private final DataElementOperand operand;

  /** Used by Hibernate when loading a data dimension item. */
  DataElementOperandComponent() {
    this(new DataElementOperand());
  }

  DataElementOperandComponent(DataElementOperand operand) {
    this.operand = operand;
  }

  DataElementOperand operand() {
    return operand;
  }

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "dataelementoperand_dataelementid",
      foreignKey = @ForeignKey(name = "fk_datadimensionitem_dataelementoperand_dataelementid"))
  DataElement getDataElement() {
    return operand.getDataElement();
  }

  void setDataElement(DataElement dataElement) {
    operand.setDataElement(dataElement);
  }

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "dataelementoperand_categoryoptioncomboid",
      foreignKey =
          @ForeignKey(name = "fk_datadimensionitem_dataelementoperand_categoryoptioncomboid"))
  CategoryOptionCombo getCategoryOptionCombo() {
    return operand.getCategoryOptionCombo();
  }

  void setCategoryOptionCombo(CategoryOptionCombo categoryOptionCombo) {
    operand.setCategoryOptionCombo(categoryOptionCombo);
  }
}
