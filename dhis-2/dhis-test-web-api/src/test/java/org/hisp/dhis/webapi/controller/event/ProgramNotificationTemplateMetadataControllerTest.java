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
package org.hisp.dhis.webapi.controller.event;

import static org.hisp.dhis.http.HttpAssertions.assertStatus;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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

/** Tests how program notification templates are imported, served and updated through the API. */
@Transactional
class ProgramNotificationTemplateMetadataControllerTest
    extends PostgresControllerIntegrationTestBase {

  private static final String METADATA =
      """
      {
        "userGroups": [{"id": "pntUsrGrp01", "name": "Pnt user group"}],
        "dataElements": [
          {"id": "pntDataEl01", "name": "Pnt email", "shortName": "Pnt email",
           "valueType": "EMAIL", "domainType": "TRACKER", "aggregationType": "NONE"}
        ],
        "trackedEntityAttributes": [
          {"id": "pntAttrib01", "name": "Pnt phone", "shortName": "Pnt phone",
           "valueType": "PHONE_NUMBER", "aggregationType": "NONE"}
        ],
        "programNotificationTemplates": [
          {"id": "pntProgTpl1", "code": "PNT_PROGRAM", "name": "Enrollment message",
           "notificationTrigger": "ENROLLMENT", "notificationRecipient": "USER_GROUP",
           "recipientUserGroup": {"id": "pntUsrGrp01"}, "subjectTemplate": "Subject",
           "messageTemplate": "Hello V{enrollment_date}", "notifyUsersInHierarchyOnly": true,
           "notifyParentOrganisationUnitOnly": false, "sendRepeatable": true,
           "translations": [
             {"locale": "fr", "property": "SUBJECT_TEMPLATE", "value": "Sujet"},
             {"locale": "fr", "property": "MESSAGE_TEMPLATE", "value": "Bonjour"}]},
          {"id": "pntStageTp1", "name": "Due date reminder",
           "notificationTrigger": "SCHEDULED_DAYS_DUE_DATE", "relativeScheduledDays": -2,
           "notificationRecipient": "ORGANISATION_UNIT_CONTACT",
           "deliveryChannels": ["SMS", "EMAIL"], "messageTemplate": "Due soon"},
          {"id": "pntDeTempl1", "name": "Data element recipient",
           "notificationTrigger": "COMPLETION", "notificationRecipient": "DATA_ELEMENT",
           "recipientDataElement": {"id": "pntDataEl01"}, "messageTemplate": "Completed"},
          {"id": "pntAttrTpl1", "name": "Attribute recipient",
           "notificationTrigger": "PROGRAM_RULE", "notificationRecipient": "PROGRAM_ATTRIBUTE",
           "recipientProgramAttribute": {"id": "pntAttrib01"}, "messageTemplate": "Rule fired"}
        ],
        "programs": [
          {"id": "pntProgra01", "name": "Pnt program", "shortName": "Pnt program",
           "programType": "WITHOUT_REGISTRATION",
           "notificationTemplates": [{"id": "pntProgTpl1"}, {"id": "pntAttrTpl1"}]}
        ],
        "programStages": [
          {"id": "pntStage001", "name": "Pnt stage", "program": {"id": "pntProgra01"},
           "notificationTemplates": [{"id": "pntStageTp1"}, {"id": "pntDeTempl1"}]}
        ]
      }
      """;

  @Autowired private EntityManagerFactory entityManagerFactory;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  void testSchemaReportsPropertiesLengthsAndRequiredFields() {
    JsonArray properties =
        GET("/schemas/programNotificationTemplate").content(HttpStatus.OK).getArray("properties");

    assertEquals(
        Set.of(
            "access",
            "attributeValues",
            "code",
            "created",
            "createdBy",
            "deliveryChannels",
            "displayMessageTemplate",
            "displayName",
            "displaySubjectTemplate",
            "href",
            "id",
            "lastUpdated",
            "lastUpdatedBy",
            "messageTemplate",
            "name",
            "notificationRecipient",
            "notificationTrigger",
            "notifyParentOrganisationUnitOnly",
            "notifyUsersInHierarchyOnly",
            "recipientDataElement",
            "recipientProgramAttribute",
            "recipientUserGroup",
            "relativeScheduledDays",
            "sendRepeatable",
            "sharing",
            "subjectTemplate",
            "translation",
            "user"),
        propertyNames(properties, false));
    assertEquals(
        Set.of(
            "code",
            "created",
            "deliveryChannels",
            "id",
            "lastUpdated",
            "lastUpdatedBy",
            "messageTemplate",
            "name",
            "notificationRecipient",
            "notificationTrigger",
            "notifyParentOrganisationUnitOnly",
            "notifyUsersInHierarchyOnly",
            "recipientDataElement",
            "recipientProgramAttribute",
            "recipientUserGroup",
            "relativeScheduledDays",
            "sendRepeatable",
            "subjectTemplate",
            "translation"),
        propertyNames(properties, true));
    assertEquals(
        Set.of("messageTemplate", "name", "sendRepeatable"), requiredPropertyNames(properties));
    assertEquals(230, property(properties, "name").getNumber("length").intValue());
    assertEquals(100, property(properties, "subjectTemplate").getNumber("length").intValue());
    assertEquals(
        Integer.MAX_VALUE, property(properties, "messageTemplate").getNumber("length").intValue());
    JsonObject code = property(properties, "code");
    assertEquals(50, code.getNumber("length").intValue());
    assertTrue(code.getBoolean("unique").booleanValue());
  }

  @Test
  void testImportWritesTheTemplateColumnsAndReimportKeepsTheRows() {
    importMetadata();

    Map<String, Object> programTemplate = new HashMap<>();
    programTemplate.put("code", "PNT_PROGRAM");
    programTemplate.put("name", "Enrollment message");
    programTemplate.put("relativescheduleddays", null);
    programTemplate.put("usergroup", "pntUsrGrp01");
    programTemplate.put("attribute", null);
    programTemplate.put("dataelement", null);
    programTemplate.put("subjecttemplate", "Subject");
    programTemplate.put("messagetemplate", "Hello V{enrollment_date}");
    programTemplate.put("notifyparentorganisationunitonly", false);
    programTemplate.put("notifyusersinhierarchyonly", true);
    programTemplate.put("sendrepeatable", true);
    programTemplate.put("notificationtrigger", "ENROLLMENT");
    programTemplate.put("notificationrecipienttype", "USER_GROUP");
    programTemplate.put("translations", "MESSAGE_TEMPLATE=Bonjour, SUBJECT_TEMPLATE=Sujet");
    programTemplate.put("program", "pntProgra01");
    programTemplate.put("programstage", null);
    assertEquals(programTemplate, row("pntProgTpl1"));

    Map<String, Object> stageTemplate = row("pntStageTp1");
    assertEquals(-2, stageTemplate.get("relativescheduleddays"));
    assertEquals("SCHEDULED_DAYS_DUE_DATE", stageTemplate.get("notificationtrigger"));
    assertEquals(Boolean.FALSE, stageTemplate.get("sendrepeatable"));
    assertEquals("pntStage001", stageTemplate.get("programstage"));
    assertNull(stageTemplate.get("translations"));
    assertEquals("pntDataEl01", row("pntDeTempl1").get("dataelement"));
    assertEquals("pntAttrib01", row("pntAttrTpl1").get("attribute"));
    Map<String, List<String>> channels =
        Map.of(
            "pntAttrTpl1", List.of("SMS"),
            "pntDeTempl1", List.of("EMAIL"),
            "pntStageTp1", List.of("EMAIL", "SMS"));
    assertEquals(channels, deliveryChannelRows());

    importMetadata();

    assertEquals(
        List.of("pntAttrTpl1", "pntDeTempl1", "pntProgTpl1", "pntStageTp1"), templateRowUids());
    assertEquals(programTemplate, row("pntProgTpl1"));
    assertEquals(channels, deliveryChannelRows());
  }

  @Test
  void testGetServesTheTemplateWithItsReferencesAndTranslations() {
    importMetadata();

    JsonObject template = getTemplate("pntProgTpl1");

    assertEquals(
        Set.of(
            "access",
            "attributeValues",
            "code",
            "created",
            "deliveryChannels",
            "displayMessageTemplate",
            "displayName",
            "displaySubjectTemplate",
            "href",
            "id",
            "lastUpdated",
            "lastUpdatedBy",
            "messageTemplate",
            "name",
            "notificationRecipient",
            "notificationTrigger",
            "notifyParentOrganisationUnitOnly",
            "notifyUsersInHierarchyOnly",
            "recipientUserGroup",
            "sendRepeatable",
            "sharing",
            "subjectTemplate",
            "translations"),
        Set.copyOf(template.names()));
    assertEquals("PNT_PROGRAM", template.getString("code").string());
    assertEquals("Enrollment message", template.getString("displayName").string());
    assertEquals("pntUsrGrp01", template.getString("recipientUserGroup.id").string());
    assertEquals("ENROLLMENT", template.getString("notificationTrigger").string());
    assertEquals("USER_GROUP", template.getString("notificationRecipient").string());
    assertTrue(template.getBoolean("sendRepeatable").booleanValue());
    assertTrue(template.getBoolean("notifyUsersInHierarchyOnly").booleanValue());
    assertEquals(2, template.getArray("translations").size());
    assertEquals(
        "pntDataEl01", getTemplate("pntDeTempl1").getString("recipientDataElement.id").string());
    assertEquals(
        "pntAttrib01",
        getTemplate("pntAttrTpl1").getString("recipientProgramAttribute.id").string());
    assertEquals(
        List.of("EMAIL", "SMS"),
        getTemplate("pntStageTp1").getArray("deliveryChannels").stringValues().stream()
            .sorted()
            .toList());

    startNewSessionWithEmptyCache();
    JsonObject french =
        GET("/programNotificationTemplates/pntProgTpl1?locale=fr"
                + "&fields=displaySubjectTemplate,displayMessageTemplate")
            .content(HttpStatus.OK);
    assertEquals("Sujet", french.getString("displaySubjectTemplate").string());
    assertEquals("Bonjour", french.getString("displayMessageTemplate").string());
  }

  @Test
  void testPutOfTheExportedTemplateUpdatesIt() throws JsonProcessingException {
    importMetadata();
    ObjectNode exported =
        (ObjectNode) new ObjectMapper().readTree(getTemplate("pntStageTp1").toJson());
    exported.put("relativeScheduledDays", 5);
    exported.put("sendRepeatable", true);
    exported.putArray("deliveryChannels").add("HTTP");

    assertStatus(
        HttpStatus.OK, PUT("/programNotificationTemplates/pntStageTp1", exported.toString()));

    Map<String, Object> row = row("pntStageTp1");
    assertEquals(5, row.get("relativescheduleddays"));
    assertEquals(Boolean.TRUE, row.get("sendrepeatable"));
    assertEquals("Due soon", row.get("messagetemplate"));
    assertEquals("pntStage001", row.get("programstage"));
    assertEquals(List.of("HTTP"), deliveryChannelRows().get("pntStageTp1"));
  }

  @Test
  void testProgramAndStageServeTheirTemplatesAndProgramKeepsThemOnJsonPatch() {
    importMetadata();

    assertEquals(Set.of("pntAttrTpl1", "pntProgTpl1"), ownerTemplateUids("/programs/pntProgra01"));
    assertEquals(
        Set.of("pntDeTempl1", "pntStageTp1"), ownerTemplateUids("/programStages/pntStage001"));

    assertStatus(
        HttpStatus.OK,
        PATCH(
            "/programs/pntProgra01", "[{'op':'replace','path':'/description','value':'patched'}]"));

    assertEquals(Set.of("pntAttrTpl1", "pntProgTpl1"), ownerTemplateUids("/programs/pntProgra01"));
    assertEquals(
        Set.of("pntDeTempl1", "pntStageTp1"), ownerTemplateUids("/programStages/pntStage001"));
    assertEquals(
        List.of("pntAttrTpl1", "pntDeTempl1", "pntProgTpl1", "pntStageTp1"), templateRowUids());
  }

  private void importMetadata() {
    assertEquals(
        "OK",
        POST("/metadata", METADATA).content(HttpStatus.OK).getString("status").string(),
        "metadata import");
    startNewSessionWithEmptyCache();
  }

  /** The template as served in a new session, read from the database. */
  private JsonObject getTemplate(String uid) {
    startNewSessionWithEmptyCache();
    return GET("/programNotificationTemplates/{uid}", uid).content(HttpStatus.OK);
  }

  private Set<String> ownerTemplateUids(String ownerPath) {
    startNewSessionWithEmptyCache();
    return GET(ownerPath)
        .content(HttpStatus.OK)
        .getArray("notificationTemplates")
        .asList(JsonObject.class)
        .stream()
        .map(t -> t.getString("id").string())
        .collect(Collectors.toSet());
  }

  /** Later reads must hit the database, not the session or second-level cache. */
  private void startNewSessionWithEmptyCache() {
    startNewRequestSession();
    entityManagerFactory.getCache().evictAll();
  }

  /**
   * The template row with its references as uids and its translations as sorted {@code
   * property=value} pairs, since the order of the jsonb array is not stable.
   */
  private Map<String, Object> row(String uid) {
    startNewRequestSession();
    return jdbcTemplate.queryForMap(
        "select t.code, t.name, t.relativescheduleddays, ug.uid as usergroup,"
            + " tea.uid as attribute, de.uid as dataelement, t.subjecttemplate,"
            + " t.messagetemplate, t.notifyparentorganisationunitonly,"
            + " t.notifyusersinhierarchyonly, t.sendrepeatable, t.notificationtrigger,"
            + " t.notificationrecipienttype,"
            + " (select string_agg(tr->>'property' || '=' || (tr->>'value'), ', '"
            + " order by tr->>'property') from jsonb_array_elements(t.translations) tr)"
            + " as translations,"
            + " p.uid as program, ps.uid as programstage"
            + " from programnotificationtemplate t"
            + " left join usergroup ug on ug.usergroupid = t.usergroupid"
            + " left join trackedentityattribute tea"
            + " on tea.trackedentityattributeid = t.trackedentityattributeid"
            + " left join dataelement de on de.dataelementid = t.dataelementid"
            + " left join program p on p.programid = t.programid"
            + " left join programstage ps on ps.programstageid = t.programstageid"
            + " where t.uid = ?",
        uid);
  }

  /** Delivery channel rows by template uid, each list sorted. */
  private Map<String, List<String>> deliveryChannelRows() {
    startNewRequestSession();
    return jdbcTemplate
        .queryForList(
            "select t.uid, c.deliverychannel from programnotificationtemplate_deliverychannel c"
                + " join programnotificationtemplate t"
                + " on t.programnotificationtemplateid = c.programnotificationtemplatedeliverychannelid"
                + " order by t.uid, c.deliverychannel")
        .stream()
        .collect(
            Collectors.groupingBy(
                r -> (String) r.get("uid"),
                Collectors.mapping(r -> (String) r.get("deliverychannel"), Collectors.toList())));
  }

  private List<String> templateRowUids() {
    startNewRequestSession();
    return jdbcTemplate.queryForList(
        "select uid from programnotificationtemplate order by uid", String.class);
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
