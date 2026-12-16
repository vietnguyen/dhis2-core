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
import org.hisp.dhis.http.HttpStatus;
import org.hisp.dhis.jsontree.JsonArray;
import org.hisp.dhis.jsontree.JsonObject;
import org.hisp.dhis.test.webapi.PostgresControllerIntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Tests how program rule actions are imported, served and updated through the metadata API. */
@Transactional
class ProgramRuleActionMetadataControllerTest extends PostgresControllerIntegrationTestBase {

  private static final String RULE_UID = "praRule0001";

  private static final List<String> ACTION_UIDS =
      List.of(
          "praHideFi01",
          "praHideOp01",
          "praHideSe01",
          "praHideSt01",
          "praKvPair01",
          "praMessag01",
          "praShowOg01");

  private static final String KEY_VALUE_PAIR_ACTION =
      """
      {"id": "praKvPair01", "code": "PRA_KV_PAIR", "programRule": {"id": "praRule0001"},
       "programRuleActionType": "DISPLAYKEYVALUEPAIR", "location": "feedback",
       "content": "Key", "data": "#{value} + 1", "priority": 3,
       "programIndicator": {"id": "praIndica01"}, "legendSet": {"id": "praLegend01"},
       "programRuleActionEvaluationTime": "ON_COMPLETE",
       "programRuleActionEvaluationEnvironments": ["WEB"],
       "translations": [{"locale": "fr", "property": "CONTENT", "value": "Cle"}]}
      """;

  private static final String METADATA =
      """
      {
        "options": [
          {"id": "praOption01", "name": "Pra option", "code": "PRA_OPTION",
           "optionSet": {"id": "praOptSet01"}}
        ],
        "optionSets": [
          {"id": "praOptSet01", "name": "Pra option set", "valueType": "TEXT",
           "options": [{"id": "praOption01"}]}
        ],
        "optionGroups": [
          {"id": "praOptGrp01", "name": "Pra option group", "shortName": "Pra option group",
           "optionSet": {"id": "praOptSet01"}, "options": [{"id": "praOption01"}]}
        ],
        "legendSets": [
          {"id": "praLegend01", "name": "Pra legend set"}
        ],
        "dataElements": [
          {"id": "praDataEl01", "name": "Pra data element", "shortName": "Pra data element",
           "valueType": "TEXT", "domainType": "TRACKER", "aggregationType": "NONE",
           "optionSet": {"id": "praOptSet01"}}
        ],
        "trackedEntityAttributes": [
          {"id": "praAttrib01", "name": "Pra attribute", "shortName": "Pra attribute",
           "valueType": "TEXT", "aggregationType": "NONE"}
        ],
        "trackedEntityTypes": [
          {"id": "praTeType01", "name": "Pra type", "shortName": "Pra type"}
        ],
        "programs": [
          {"id": "praProgra01", "name": "Pra program", "shortName": "Pra program",
           "programType": "WITH_REGISTRATION", "trackedEntityType": {"id": "praTeType01"},
           "programStages": [{"id": "praStage001"}],
           "programTrackedEntityAttributes": [{"trackedEntityAttribute": {"id": "praAttrib01"}}]}
        ],
        "programStages": [
          {"id": "praStage001", "name": "Pra stage", "program": {"id": "praProgra01"},
           "programStageDataElements": [{"dataElement": {"id": "praDataEl01"}}],
           "programStageSections": [{"id": "praSectio01"}]}
        ],
        "programStageSections": [
          {"id": "praSectio01", "name": "Pra section", "sortOrder": 1,
           "programStage": {"id": "praStage001"}, "dataElements": [{"id": "praDataEl01"}]}
        ],
        "programIndicators": [
          {"id": "praIndica01", "name": "Pra indicator", "shortName": "Pra indicator",
           "program": {"id": "praProgra01"}, "expression": "1", "analyticsType": "EVENT"}
        ],
        "programNotificationTemplates": [
          {"id": "praTempl001", "name": "Pra template", "messageTemplate": "Hello",
           "notificationTrigger": "PROGRAM_RULE", "notificationRecipient": "PROGRAM_ATTRIBUTE",
           "recipientProgramAttribute": {"id": "praAttrib01"}}
        ],
        "programRules": [
          {"id": "praRule0001", "name": "Pra rule", "program": {"id": "praProgra01"},
           "condition": "true",
           "programRuleActions": [
             {"id": "praHideFi01"}, {"id": "praHideOp01"}, {"id": "praHideSe01"},
             {"id": "praHideSt01"}, {"id": "praKvPair01"}, {"id": "praMessag01"},
             {"id": "praShowOg01"}]}
        ],
        "programRuleActions": [
          %s,
          {"id": "praMessag01", "programRule": {"id": "praRule0001"},
           "programRuleActionType": "SENDMESSAGE", "templateUid": "praTempl001"},
          {"id": "praHideSe01", "programRule": {"id": "praRule0001"},
           "programRuleActionType": "HIDESECTION", "programStageSection": {"id": "praSectio01"}},
          {"id": "praHideSt01", "programRule": {"id": "praRule0001"},
           "programRuleActionType": "HIDEPROGRAMSTAGE", "programStage": {"id": "praStage001"}},
          {"id": "praHideOp01", "programRule": {"id": "praRule0001"},
           "programRuleActionType": "HIDEOPTION", "dataElement": {"id": "praDataEl01"},
           "option": {"id": "praOption01"}},
          {"id": "praShowOg01", "programRule": {"id": "praRule0001"},
           "programRuleActionType": "SHOWOPTIONGROUP", "dataElement": {"id": "praDataEl01"},
           "optionGroup": {"id": "praOptGrp01"}},
          {"id": "praHideFi01", "programRule": {"id": "praRule0001"},
           "programRuleActionType": "HIDEFIELD",
           "trackedEntityAttribute": {"id": "praAttrib01"}}
        ]
      }
      """
          .formatted(KEY_VALUE_PAIR_ACTION);

  @Autowired private EntityManagerFactory entityManagerFactory;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  void testSchemaReportsPropertiesLengthsAndRequiredFields() {
    JsonArray properties =
        GET("/schemas/programRuleAction").content(HttpStatus.OK).getArray("properties");

    assertEquals(
        Set.of(
            "access",
            "attributeValues",
            "code",
            "content",
            "created",
            "createdBy",
            "data",
            "dataElement",
            "displayContent",
            "displayName",
            "evaluationEnvironment",
            "evaluationTime",
            "href",
            "id",
            "lastUpdated",
            "lastUpdatedBy",
            "legendSet",
            "location",
            "name",
            "option",
            "optionGroup",
            "priority",
            "programIndicator",
            "programRule",
            "programRuleActionType",
            "programStage",
            "programStageSection",
            "sharing",
            "templateUid",
            "trackedEntityAttribute",
            "translation",
            "user"),
        propertyNames(properties, false));
    assertEquals(
        Set.of(
            "code",
            "content",
            "created",
            "data",
            "dataElement",
            "evaluationEnvironment",
            "evaluationTime",
            "id",
            "lastUpdated",
            "lastUpdatedBy",
            "legendSet",
            "location",
            "option",
            "optionGroup",
            "priority",
            "programIndicator",
            "programRule",
            "programRuleActionType",
            "programStage",
            "programStageSection",
            "trackedEntityAttribute",
            "translation"),
        propertyNames(properties, true));
    assertEquals(
        Set.of("evaluationTime", "programRuleActionType"), requiredPropertyNames(properties));
    assertEquals(Integer.MAX_VALUE, property(properties, "content").getNumber("length").intValue());
    assertEquals(Integer.MAX_VALUE, property(properties, "data").getNumber("length").intValue());
    assertEquals(255, property(properties, "location").getNumber("length").intValue());
    JsonObject code = property(properties, "code");
    assertEquals(50, code.getNumber("length").intValue());
    assertTrue(code.getBoolean("unique").booleanValue());
  }

  @Test
  void testImportWritesTheActionColumnsAndReimportKeepsTheRows() {
    importMetadata();

    Map<String, Object> keyValuePair = new HashMap<>();
    keyValuePair.put("code", "PRA_KV_PAIR");
    keyValuePair.put("programrule", RULE_UID);
    keyValuePair.put("actiontype", "DISPLAYKEYVALUEPAIR");
    keyValuePair.put("location", "feedback");
    keyValuePair.put("content", "Key");
    keyValuePair.put("data", "#{value} + 1");
    keyValuePair.put("priority", 3);
    keyValuePair.put("evaluationtime", "ON_COMPLETE");
    keyValuePair.put("environments", "WEB");
    keyValuePair.put(
        "translations", "[{\"value\": \"Cle\", \"locale\": \"fr\", \"property\": \"CONTENT\"}]");
    keyValuePair.put("references", "programindicator=praIndica01,legendset=praLegend01");
    assertEquals(keyValuePair, row("praKvPair01"));
    assertEquals("template=praTempl001", row("praMessag01").get("references"));
    assertEquals("programstagesection=praSectio01", row("praHideSe01").get("references"));
    assertEquals("programstage=praStage001", row("praHideSt01").get("references"));
    assertEquals(
        "dataelement=praDataEl01,option=praOption01", row("praHideOp01").get("references"));
    assertEquals(
        "dataelement=praDataEl01,optiongroup=praOptGrp01", row("praShowOg01").get("references"));
    assertEquals("attribute=praAttrib01", row("praHideFi01").get("references"));
    Map<String, Object> defaults = row("praHideFi01");
    assertEquals("ALWAYS", defaults.get("evaluationtime"));
    assertEquals("ANDROID,WEB", defaults.get("environments"));

    assertEquals(
        "OK",
        POST("/metadata", "{\"programRuleActions\": [%s]}".formatted(KEY_VALUE_PAIR_ACTION))
            .content(HttpStatus.OK)
            .getString("status")
            .string());

    assertEquals(ACTION_UIDS, actionRowUids());
    assertEquals(keyValuePair, row("praKvPair01"));
  }

  @Test
  void testGetServesTheActionWithItsReferences() {
    importMetadata();

    JsonObject action = getAction("praKvPair01");

    assertEquals(
        Set.of(
            "access",
            "attributeValues",
            "code",
            "content",
            "created",
            "data",
            "displayContent",
            "href",
            "id",
            "lastUpdated",
            "lastUpdatedBy",
            "legendSet",
            "location",
            "priority",
            "programIndicator",
            "programRule",
            "programRuleActionType",
            "sharing",
            "translations"),
        Set.copyOf(action.names()));
    assertEquals("PRA_KV_PAIR", action.getString("code").string());
    assertEquals(RULE_UID, action.getString("programRule.id").string());
    assertEquals("praIndica01", action.getString("programIndicator.id").string());
    assertEquals("praLegend01", action.getString("legendSet.id").string());
    assertEquals("Key", action.getString("displayContent").string());
    assertEquals(3, action.getNumber("priority").intValue());
    assertEquals(Set.of("users", "userGroups"), Set.copyOf(action.getObject("sharing").names()));
    assertEquals(
        "Cle",
        GET("/programRuleActions/{uid}?locale=fr&fields=displayContent", "praKvPair01")
            .content(HttpStatus.OK)
            .getString("displayContent")
            .string());
    assertEquals("praTempl001", getAction("praMessag01").getString("templateUid").string());
    assertEquals(
        "praAttrib01", getAction("praHideFi01").getString("trackedEntityAttribute.id").string());
    assertEquals("praOptGrp01", getAction("praShowOg01").getString("optionGroup.id").string());
    assertEquals("praOption01", getAction("praHideOp01").getString("option.id").string());
  }

  @Test
  void testPutOfTheExportedActionUpdatesIt() throws JsonProcessingException {
    importMetadata();
    ObjectNode exported =
        (ObjectNode) new ObjectMapper().readTree(getAction("praKvPair01").toJson());
    exported.put("content", "Changed key");
    exported.put("priority", 5);
    exported.put("programRuleActionEvaluationTime", "ON_DATA_ENTRY");

    assertStatus(HttpStatus.OK, PUT("/programRuleActions/praKvPair01", exported.toString()));

    Map<String, Object> row = row("praKvPair01");
    assertEquals("Changed key", row.get("content"));
    assertEquals(5, row.get("priority"));
    assertEquals("ON_DATA_ENTRY", row.get("evaluationtime"));
    assertEquals(
        "[{\"value\": \"Cle\", \"locale\": \"fr\", \"property\": \"CONTENT\"}]",
        row.get("translations"));
    assertEquals("PRA_KV_PAIR", row.get("code"));
    assertEquals(RULE_UID, row.get("programrule"));
    assertEquals("programindicator=praIndica01,legendset=praLegend01", row.get("references"));
  }

  @Test
  void testProgramRuleServesItsActionsAndKeepsThemOnJsonPatch() {
    importMetadata();

    assertEquals(Set.copyOf(ACTION_UIDS), ruleActionUids());

    assertStatus(
        HttpStatus.OK,
        PATCH(
            "/programRules/" + RULE_UID,
            "[{'op':'replace','path':'/description','value':'patched'}]"));

    assertEquals(Set.copyOf(ACTION_UIDS), ruleActionUids());
    assertEquals(ACTION_UIDS, actionRowUids());
  }

  private void importMetadata() {
    assertEquals(
        "OK",
        POST("/metadata", METADATA).content(HttpStatus.OK).getString("status").string(),
        "metadata import");
    startNewSessionWithEmptyCache();
  }

  /** The action as served in a new session, read from the database. */
  private JsonObject getAction(String uid) {
    startNewSessionWithEmptyCache();
    return GET("/programRuleActions/{uid}", uid).content(HttpStatus.OK);
  }

  private Set<String> ruleActionUids() {
    startNewSessionWithEmptyCache();
    return GET("/programRules/{uid}", RULE_UID)
        .content(HttpStatus.OK)
        .getArray("programRuleActions")
        .asList(JsonObject.class)
        .stream()
        .map(a -> a.getString("id").string())
        .collect(Collectors.toSet());
  }

  /** Later reads must hit the database, not the session or second-level cache. */
  private void startNewSessionWithEmptyCache() {
    startNewRequestSession();
    entityManagerFactory.getCache().evictAll();
  }

  /** The action row, with its non-null references as {@code column=uid} pairs. */
  private Map<String, Object> row(String uid) {
    startNewRequestSession();
    return jdbcTemplate.queryForMap(
        "select pra.code, pr.uid as programrule, pra.actiontype, pra.location, pra.content,"
            + " pra.data, pra.priority, pra.evaluationtime,"
            + " (select string_agg(e, ',' order by e)"
            + " from jsonb_array_elements_text(pra.environments) e) as environments,"
            + " pra.translations::text as translations,"
            + " concat_ws(',', 'dataelement=' || de.uid, 'attribute=' || tea.uid,"
            + " 'programindicator=' || pi.uid, 'programstagesection=' || pss.uid,"
            + " 'programstage=' || ps.uid, 'template=' || pnt.uid, 'option=' || o.uid,"
            + " 'optiongroup=' || og.uid, 'legendset=' || ls.uid) as references"
            + " from programruleaction pra"
            + " left join programrule pr on pr.programruleid = pra.programruleid"
            + " left join dataelement de on de.dataelementid = pra.dataelementid"
            + " left join trackedentityattribute tea"
            + " on tea.trackedentityattributeid = pra.trackedentityattributeid"
            + " left join programindicator pi on pi.programindicatorid = pra.programindicatorid"
            + " left join programstagesection pss"
            + " on pss.programstagesectionid = pra.programstagesectionid"
            + " left join programstage ps on ps.programstageid = pra.programstageid"
            + " left join programnotificationtemplate pnt"
            + " on pnt.programnotificationtemplateid = pra.notificationtemplateid"
            + " left join optionvalue o on o.optionvalueid = pra.optionid"
            + " left join optiongroup og on og.optiongroupid = pra.optiongroupid"
            + " left join maplegendset ls on ls.maplegendsetid = pra.legendsetid"
            + " where pra.uid = ?",
        uid);
  }

  /** Uids of all action rows of the program rule. */
  private List<String> actionRowUids() {
    startNewRequestSession();
    return jdbcTemplate.queryForList(
        "select pra.uid from programruleaction pra"
            + " join programrule pr on pr.programruleid = pra.programruleid"
            + " where pr.uid = ? order by pra.uid",
        String.class,
        RULE_UID);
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
