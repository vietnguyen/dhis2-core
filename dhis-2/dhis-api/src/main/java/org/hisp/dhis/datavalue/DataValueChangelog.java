/*
 * Copyright (c) 2004-2022, University of Oslo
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
package org.hisp.dhis.datavalue;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import java.util.Date;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.hisp.dhis.category.CategoryOptionCombo;
import org.hisp.dhis.common.DxfNamespaces;
import org.hisp.dhis.common.adapter.JacksonPeriodDeserializer;
import org.hisp.dhis.common.adapter.JacksonPeriodSerializer;
import org.hisp.dhis.dataelement.DataElement;
import org.hisp.dhis.organisationunit.OrganisationUnit;
import org.hisp.dhis.period.Period;

/**
 * @author Quang Nguyen
 * @author Halvdan Hoem Grelland
 */
@Entity
@Table(
    name = "datavalueaudit",
    indexes = @Index(name = "id_datavalueaudit_created", columnList = "created"))
@Setter
@EqualsAndHashCode
@ToString
public class DataValueChangelog {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "datavalueaudit_sequence")
  @SequenceGenerator(
      name = "datavalueaudit_sequence",
      sequenceName = "datavalueaudit_sequence",
      allocationSize = 1)
  @Column(name = "datavalueauditid")
  @Getter
  @ToString.Exclude
  @EqualsAndHashCode.Exclude
  private long id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "dataelementid",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_datavalueaudit_dataelementid"))
  private DataElement dataElement;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "periodid",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_datavalueaudit_periodid"))
  private Period period;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "organisationunitid",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_datavalueaudit_organisationunitid"))
  private OrganisationUnit organisationUnit;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "categoryoptioncomboid",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_datavalueaudit_categoryoptioncomboid"))
  private CategoryOptionCombo categoryOptionCombo;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "attributeoptioncomboid",
      nullable = false,
      foreignKey = @ForeignKey(name = "fk_datavalueaudit_attributeoptioncomboid"))
  private CategoryOptionCombo attributeOptionCombo;

  @Column(name = "value", length = 50000)
  private String value;

  @Column(name = "modifiedby", length = 100)
  private String modifiedBy;

  @Column(name = "created")
  @Temporal(TemporalType.TIMESTAMP)
  private Date created;

  @Column(name = "audittype", length = 100, nullable = false)
  @Enumerated(EnumType.STRING)
  private DataValueChangelogType type;

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public DataElement getDataElement() {
    return dataElement;
  }

  @JsonProperty
  @JsonSerialize(using = JacksonPeriodSerializer.class)
  @JsonDeserialize(using = JacksonPeriodDeserializer.class)
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public Period getPeriod() {
    return period;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public OrganisationUnit getOrganisationUnit() {
    return organisationUnit;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public CategoryOptionCombo getCategoryOptionCombo() {
    return categoryOptionCombo;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public CategoryOptionCombo getAttributeOptionCombo() {
    return attributeOptionCombo;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public String getValue() {
    return value;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public String getModifiedBy() {
    return modifiedBy;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public Date getCreated() {
    return created;
  }

  @JsonProperty("auditType")
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public DataValueChangelogType getType() {
    return type;
  }
}
