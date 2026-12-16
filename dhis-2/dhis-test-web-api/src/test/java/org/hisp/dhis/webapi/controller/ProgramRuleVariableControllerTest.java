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

import static org.hisp.dhis.http.HttpAssertions.assertStatus;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.EntityManagerFactory;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.hisp.dhis.feedback.ErrorCode;
import org.hisp.dhis.http.HttpStatus;
import org.hisp.dhis.jsontree.JsonArray;
import org.hisp.dhis.jsontree.JsonObject;
import org.hisp.dhis.test.webapi.PostgresControllerIntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Tests how program rule variables are imported, served and updated through the API. */
@Transactional
class ProgramRuleVariableControllerTest extends PostgresControllerIntegrationTestBase {

  private static final String PROGRAM_UID = "prvProgra01";

  private static final String METADATA =
      """
      {
        "dataElements": [
          {"id": "prvDataEl01", "name": "Prv data element", "shortName": "Prv data element",
           "valueType": "INTEGER", "domainType": "TRACKER", "aggregationType": "NONE"}
        ],
        "trackedEntityAttributes": [
          {"id": "prvAttrib01", "name": "Prv attribute", "shortName": "Prv attribute",
           "valueType": "PHONE_NUMBER", "aggregationType": "NONE"}
        ],
        "programs": [
          {"id": "prvProgra01", "name": "Prv program", "shortName": "Prv program",
           "programType": "WITHOUT_REGISTRATION"}
        ],
        "programStages": [
          {"id": "prvStage001", "name": "Prv stage", "program": {"id": "prvProgra01"}}
        ],
        "programRuleVariables": [
          {"id": "prvStageV01", "code": "PRV_STAGE", "name": "stage_var",
           "program": {"id": "prvProgra01"},
           "programRuleVariableSourceType": "DATAELEMENT_NEWEST_EVENT_PROGRAM_STAGE",
           "dataElement": {"id": "prvDataEl01"}, "programStage": {"id": "prvStage001"},
           "useCodeForOptionSet": true, "valueType": "INTEGER",
           "translations": [{"locale": "fr", "property": "NAME", "value": "variable_etape"}]},
          {"id": "prvCalcV001", "name": "calc_var", "program": {"id": "prvProgra01"},
           "programRuleVariableSourceType": "CALCULATED_VALUE", "valueType": "NUMBER"},
          {"id": "prvAttrV001", "name": "attr_var", "program": {"id": "prvProgra01"},
           "programRuleVariableSourceType": "TEI_ATTRIBUTE",
           "trackedEntityAttribute": {"id": "prvAttrib01"}}
        ]
      }
      """;

  @Autowired private EntityManagerFactory entityManagerFactory;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  void testSchemaReportsPropertiesLengthsAndRequiredFields() {
    JsonArray properties =
        GET("/schemas/programRuleVariable").content(HttpStatus.OK).getArray("properties");

    assertEquals(
        Set.of(
            "access",
            "attributeValues",
            "code",
            "created",
            "createdBy",
            "dataElement",
            "displayName",
            "href",
            "id",
            "lastUpdated",
            "lastUpdatedBy",
            "name",
            "program",
            "programRuleVariableSourceType",
            "programStage",
            "sharing",
            "trackedEntityAttribute",
            "translation",
            "useCodeForOptionSet",
            "user",
            "valueType"),
        propertyNames(properties, false));
    assertEquals(
        Set.of(
            "code",
            "created",
            "dataElement",
            "id",
            "lastUpdated",
            "lastUpdatedBy",
            "name",
            "program",
            "programRuleVariableSourceType",
            "programStage",
            "trackedEntityAttribute",
            "translation",
            "useCodeForOptionSet",
            "valueType"),
        propertyNames(properties, true));
    assertEquals(
        Set.of("name", "program", "programRuleVariableSourceType", "valueType"),
        requiredPropertyNames(properties));
    assertEquals(230, property(properties, "name").getNumber("length").intValue());
    JsonObject code = property(properties, "code");
    assertEquals(50, code.getNumber("length").intValue());
    assertTrue(code.getBoolean("unique").booleanValue());
  }

  @Test
  void testImportWritesTheVariableColumnsAndReimportKeepsTheRows() {
    importMetadata();

    Map<String, Object> stageVariable = new HashMap<>();
    stageVariable.put("code", "PRV_STAGE");
    stageVariable.put("name", "stage_var");
    stageVariable.put(
        "translations",
        "[{\"value\": \"variable_etape\", \"locale\": \"fr\", \"property\": \"NAME\"}]");
    stageVariable.put("program", PROGRAM_UID);
    stageVariable.put("sourcetype", "DATAELEMENT_NEWEST_EVENT_PROGRAM_STAGE");
    stageVariable.put("attribute", null);
    stageVariable.put("dataelement", "prvDataEl01");
    stageVariable.put("usecodeforoptionset", true);
    stageVariable.put("programstage", "prvStage001");
    stageVariable.put("valuetype", "INTEGER");
    assertEquals(stageVariable, row("prvStageV01"));
    Map<String, Object> attributeVariable = row("prvAttrV001");
    assertEquals("TEI_ATTRIBUTE", attributeVariable.get("sourcetype"));
    assertEquals("prvAttrib01", attributeVariable.get("attribute"));
    assertEquals("PHONE_NUMBER", attributeVariable.get("valuetype"));
    assertEquals(Boolean.FALSE, attributeVariable.get("usecodeforoptionset"));
    assertEquals("[]", attributeVariable.get("translations"));

    importMetadata();

    assertEquals(List.of("prvAttrV001", "prvCalcV001", "prvStageV01"), variableRowUids());
    assertEquals(stageVariable, row("prvStageV01"));
  }

  @Test
  void testGetServesTheVariableWithItsReferences() {
    importMetadata();

    JsonObject variable = getVariable("prvStageV01");

    assertEquals(
        Set.of(
            "access",
            "attributeValues",
            "code",
            "created",
            "dataElement",
            "displayName",
            "href",
            "id",
            "lastUpdated",
            "lastUpdatedBy",
            "name",
            "program",
            "programRuleVariableSourceType",
            "programStage",
            "sharing",
            "translations",
            "useCodeForOptionSet",
            "valueType"),
        Set.copyOf(variable.names()));
    assertEquals("PRV_STAGE", variable.getString("code").string());
    assertEquals("stage_var", variable.getString("displayName").string());
    assertEquals(PROGRAM_UID, variable.getString("program.id").string());
    assertEquals("prvDataEl01", variable.getString("dataElement.id").string());
    assertEquals("prvStage001", variable.getString("programStage.id").string());
    assertEquals(
        "DATAELEMENT_NEWEST_EVENT_PROGRAM_STAGE",
        variable.getString("programRuleVariableSourceType").string());
    assertEquals("INTEGER", variable.getString("valueType").string());
    assertTrue(variable.getBoolean("useCodeForOptionSet").booleanValue());
    assertEquals(
        "variable_etape",
        variable.getArray("translations").getObject(0).getString("value").string());
    assertEquals(Set.of("users", "userGroups"), Set.copyOf(variable.getObject("sharing").names()));
    assertEquals(
        "prvAttrib01", getVariable("prvAttrV001").getString("trackedEntityAttribute.id").string());
  }

  @Test
  void testPutOfTheExportedVariableUpdatesIt() throws JsonProcessingException {
    importMetadata();
    ObjectNode exported =
        (ObjectNode) new ObjectMapper().readTree(getVariable("prvStageV01").toJson());
    exported.put("name", "stage_var_renamed");
    exported.put("useCodeForOptionSet", false);
    exported.put("valueType", "NUMBER");

    assertStatus(HttpStatus.OK, PUT("/programRuleVariables/prvStageV01", exported.toString()));

    Map<String, Object> row = row("prvStageV01");
    assertEquals("stage_var_renamed", row.get("name"));
    assertEquals(Boolean.FALSE, row.get("usecodeforoptionset"));
    assertEquals("NUMBER", row.get("valuetype"));
    assertEquals("PRV_STAGE", row.get("code"));
    assertEquals("prvStage001", row.get("programstage"));
    assertEquals("prvDataEl01", row.get("dataelement"));
  }

  @Test
  void testCreateWithANameTakenInTheProgramIsRejected() {
    importMetadata();

    JsonArray errorReports =
        POST(
                "/programRuleVariables",
                """
                {"name": "calc_var", "program": {"id": "prvProgra01"},
                 "programRuleVariableSourceType": "CALCULATED_VALUE", "valueType": "TEXT"}
                """)
            .content(HttpStatus.CONFLICT)
            .getObject("response")
            .getArray("errorReports");

    assertEquals(
        List.of(ErrorCode.E4051.name()),
        errorReports.asList(JsonObject.class).stream()
            .map(e -> e.getString("errorCode").string())
            .toList());
    assertEquals(List.of("prvAttrV001", "prvCalcV001", "prvStageV01"), variableRowUids());
  }

  @Test
  void testProgramServesItsVariablesAndKeepsThemOnJsonPatch() {
    importMetadata();

    assertEquals(Set.of("prvAttrV001", "prvCalcV001", "prvStageV01"), programVariableUids());

    assertStatus(
        HttpStatus.OK,
        PATCH(
            "/programs/" + PROGRAM_UID,
            "[{'op':'replace','path':'/description','value':'patched'}]"));

    assertEquals(Set.of("prvAttrV001", "prvCalcV001", "prvStageV01"), programVariableUids());
    assertEquals(List.of("prvAttrV001", "prvCalcV001", "prvStageV01"), variableRowUids());
  }

  private void importMetadata() {
    assertEquals(
        "OK",
        POST("/metadata", METADATA).content(HttpStatus.OK).getString("status").string(),
        "metadata import");
    startNewSessionWithEmptyCache();
  }

  /** The variable as served in a new session, read from the database. */
  private JsonObject getVariable(String uid) {
    startNewSessionWithEmptyCache();
    return GET("/programRuleVariables/{uid}", uid).content(HttpStatus.OK);
  }

  private Set<String> programVariableUids() {
    startNewSessionWithEmptyCache();
    return GET("/programs/{uid}", PROGRAM_UID)
        .content(HttpStatus.OK)
        .getArray("programRuleVariables")
        .asList(JsonObject.class)
        .stream()
        .map(v -> v.getString("id").string())
        .collect(Collectors.toSet());
  }

  /** Later reads must hit the database, not the session or second-level cache. */
  private void startNewSessionWithEmptyCache() {
    startNewRequestSession();
    entityManagerFactory.getCache().evictAll();
  }

  private Map<String, Object> row(String uid) {
    startNewRequestSession();
    return jdbcTemplate.queryForMap(
        "select prv.code, prv.name, prv.translations::text as translations, p.uid as program,"
            + " prv.sourcetype, tea.uid as attribute, de.uid as dataelement,"
            + " prv.usecodeforoptionset, ps.uid as programstage, prv.valuetype"
            + " from programrulevariable prv"
            + " join program p on p.programid = prv.programid"
            + " left join trackedentityattribute tea"
            + " on tea.trackedentityattributeid = prv.trackedentityattributeid"
            + " left join dataelement de on de.dataelementid = prv.dataelementid"
            + " left join programstage ps on ps.programstageid = prv.programstageid"
            + " where prv.uid = ?",
        uid);
  }

  /** Uids of all variable rows of the program. */
  private List<String> variableRowUids() {
    startNewRequestSession();
    return jdbcTemplate.queryForList(
        "select prv.uid from programrulevariable prv"
            + " join program p on p.programid = prv.programid"
            + " where p.uid = ? order by prv.uid",
        String.class,
        PROGRAM_UID);
  }

  private static Set<String> propertyNames(JsonArray properties, boolean persistedOnly) {
    return properties.asList(JsonObject.class).stream()
        .filter(p -> !persistedOnly || p.getBoolean("persisted").booleanValue())
        .map(p -> p.getString("name").string())
        .collect(Collectors.toSet());
  }

  private static JsonObject property(JsonArray properties, String name) {
    return properties.asList(JsonObject.class).stream()
        .filter(p -> name.equals(p.getString("name").string()))
        .findFirst()
        .orElseThrow();
  }

  private static Set<String> requiredPropertyNames(JsonArray properties) {
    return properties.asList(JsonObject.class).stream()
        .filter(p -> p.getBoolean("required").booleanValue())
        .map(p -> p.getString("name").string())
        .collect(Collectors.toSet());
  }
}
