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
package org.hisp.dhis.webapi.controller;

import static java.lang.String.format;
import static org.hisp.dhis.http.HttpAssertions.assertStatus;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hisp.dhis.common.ValueType;
import org.hisp.dhis.datavalue.DataValueChangelog;
import org.hisp.dhis.http.HttpStatus;
import org.hisp.dhis.jsontree.JsonObject;
import org.hisp.dhis.schema.Property;
import org.hisp.dhis.schema.Schema;
import org.hisp.dhis.schema.SchemaService;
import org.hisp.dhis.test.webapi.PostgresControllerIntegrationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tests the aggregate data value change log ({@code /api/audits/dataValue}) output of the mapped
 * {@link DataValueChangelog} properties. A value is entered, changed and deleted, which records one
 * change log row of each type.
 */
@Transactional
class DataValueChangelogControllerTest extends PostgresControllerIntegrationTestBase {

  private static final Set<String> REFERENCES =
      Set.of(
          "dataElement",
          "period",
          "organisationUnit",
          "categoryOptionCombo",
          "attributeOptionCombo");

  private static final Set<String> MAPPED_PROPERTIES =
      Set.of(
          "dataElement",
          "period",
          "organisationUnit",
          "categoryOptionCombo",
          "attributeOptionCombo",
          "value",
          "created",
          "modifiedBy",
          "auditType");

  @Autowired private SchemaService schemaService;

  private String de;
  private String ou;
  private String coc;

  @BeforeEach
  void setUp() {
    JsonObject ccDefault =
        GET("/categoryCombos/gist?fields=id,categoryOptionCombos::ids&pageSize=1&headless=true&filter=name:eq:default")
            .content()
            .getObject(0);
    String cc = ccDefault.getString("id").string();
    coc = ccDefault.getArray("categoryOptionCombos").getString(0).string();
    ou = addOrganisationUnit("ChangelogOU");
    de = addDataElement("Changelog DE", "CHANGELOGDE", ValueType.TEXT, null, cc);
    addDataSet("Changelog DS", "CHANGELOGDS", List.of(de), List.of(ou));

    String url = format("/dataValues?de=%s&pe=202101&ou=%s&co=%s", de, ou, coc);
    for (String value : List.of("first", "second")) {
      assertStatus(HttpStatus.CREATED, POST(url + "&value=" + value));
      // each write fires the datavalue audit trigger, which records one change log row
      dbmsManager.flushSession();
      dbmsManager.clearSession();
    }
    assertStatus(HttpStatus.NO_CONTENT, DELETE(url));
    dbmsManager.flushSession();
    dbmsManager.clearSession();
  }

  @Test
  @DisplayName("Each change log row is served with its type, value, user and references")
  void testChangelogRowsServeEveryMappedProperty() {
    List<JsonObject> rows = getChangelogRows("");

    Map<String, String> valueByType = new HashMap<>();
    for (JsonObject row : rows) {
      assertEquals(de, row.getObject("dataElement").getString("id").string());
      assertEquals("202101", row.getObject("period").getString("id").string());
      assertEquals(ou, row.getObject("organisationUnit").getString("id").string());
      assertEquals(coc, row.getObject("categoryOptionCombo").getString("id").string());
      assertEquals(coc, row.getObject("attributeOptionCombo").getString("id").string());
      assertEquals("admin", row.getString("modifiedBy").string());
      assertTrue(row.getString("created").exists());
      valueByType.put(row.getString("auditType").string(), row.getString("value").string());
    }
    // a deletion records no value
    Map<String, String> expected = new HashMap<>();
    expected.put("CREATE", "first");
    expected.put("UPDATE", "second");
    expected.put("DELETE", null);
    assertEquals(expected, valueByType);
    assertEquals(MAPPED_PROPERTIES, getKeys(rows));
  }

  @Test
  @DisplayName("The owner and persisted field presets select every mapped property")
  void testOwnerAndPersistedPresetsSelectMappedProperties() {
    for (String preset : List.of(":owner", ":persisted")) {
      assertEquals(MAPPED_PROPERTIES, getKeys(getChangelogRows("&fields=" + preset)), preset);
    }
  }

  @Test
  @DisplayName(
      "The schema marks the references and the type required and reports the mapped lengths")
  void testSchemaProperties() {
    Schema schema = schemaService.getSchema(DataValueChangelog.class);

    for (String name : MAPPED_PROPERTIES) {
      Property property = schema.getProperty(name);
      assertTrue(property.isPersisted(), name);
      assertEquals(
          REFERENCES.contains(name) || "auditType".equals(name), property.isRequired(), name);
      assertEquals(REFERENCES.contains(name), property.isManyToOne(), name);
    }
    assertEquals(50000, schema.getProperty("value").getLength());
    assertEquals(100, schema.getProperty("modifiedBy").getLength());
    assertEquals(100, schema.getProperty("auditType").getLength());
  }

  private List<JsonObject> getChangelogRows(String params) {
    List<JsonObject> rows =
        GET("/audits/dataValue?de={de}" + params, de)
            .content(HttpStatus.OK)
            .getArray("dataValueAudits")
            .asList(JsonObject.class)
            .toList(row -> row);
    assertEquals(3, rows.size());
    return rows;
  }

  /** The keys of all rows: a deletion row has no value. */
  private static Set<String> getKeys(List<JsonObject> rows) {
    Set<String> keys = new HashSet<>();
    rows.forEach(row -> keys.addAll(row.names()));
    return keys;
  }
}
