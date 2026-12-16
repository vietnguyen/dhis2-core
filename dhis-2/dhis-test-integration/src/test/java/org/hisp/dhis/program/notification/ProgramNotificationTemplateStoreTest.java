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
package org.hisp.dhis.program.notification;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManagerFactory;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hibernate.Hibernate;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.id.enhanced.NoopOptimizer;
import org.hibernate.id.enhanced.SequenceStyleGenerator;
import org.hibernate.persister.collection.AbstractCollectionPersister;
import org.hibernate.persister.entity.AbstractEntityPersister;
import org.hibernate.type.ManyToOneType;
import org.hibernate.type.TextType;
import org.hisp.dhis.common.DeliveryChannel;
import org.hisp.dhis.common.IdentifiableObjectManager;
import org.hisp.dhis.common.Locale;
import org.hisp.dhis.dataelement.DataElement;
import org.hisp.dhis.program.Program;
import org.hisp.dhis.program.ProgramStage;
import org.hisp.dhis.test.integration.PostgresIntegrationTestBase;
import org.hisp.dhis.trackedentity.TrackedEntityAttribute;
import org.hisp.dhis.translation.Translation;
import org.hisp.dhis.user.User;
import org.hisp.dhis.user.UserGroup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@TestInstance(Lifecycle.PER_CLASS)
@Transactional
class ProgramNotificationTemplateStoreTest extends PostgresIntegrationTestBase {

  @Autowired private ProgramNotificationTemplateStore store;
  @Autowired private IdentifiableObjectManager manager;
  @Autowired private EntityManagerFactory entityManagerFactory;
  @Autowired private JdbcTemplate jdbcTemplate;

  @Test
  void shouldMapTemplateToItsTableAndColumns() {
    AbstractEntityPersister persister = persister();

    assertEquals("programnotificationtemplate", persister.getTableName());
    assertArrayEquals(
        new String[] {"programnotificationtemplateid"}, persister.getIdentifierColumnNames());

    Map<String, String> columns =
        Map.ofEntries(
            Map.entry("uid", "uid"),
            Map.entry("code", "code"),
            Map.entry("created", "created"),
            Map.entry("lastUpdated", "lastupdated"),
            Map.entry("lastUpdatedBy", "lastupdatedby"),
            Map.entry("name", "name"),
            Map.entry("relativeScheduledDays", "relativescheduleddays"),
            Map.entry("recipientUserGroup", "usergroupid"),
            Map.entry("recipientProgramAttribute", "trackedentityattributeid"),
            Map.entry("recipientDataElement", "dataelementid"),
            Map.entry("subjectTemplate", "subjecttemplate"),
            Map.entry("messageTemplate", "messagetemplate"),
            Map.entry("notifyParentOrganisationUnitOnly", "notifyparentorganisationunitonly"),
            Map.entry("notifyUsersInHierarchyOnly", "notifyusersinhierarchyonly"),
            Map.entry("sendRepeatable", "sendrepeatable"),
            Map.entry("notificationTrigger", "notificationtrigger"),
            Map.entry("notificationRecipient", "notificationrecipienttype"),
            Map.entry("translations", "translations"));
    columns.forEach(
        (property, column) ->
            assertEquals(
                column,
                persister.getPropertyColumnNames(property)[0].toLowerCase(),
                property + " column"));
    Set<String> properties = new HashSet<>(columns.keySet());
    properties.add("deliveryChannels");
    assertEquals(properties, Set.of(persister.getPropertyNames()));

    AbstractCollectionPersister deliveryChannels = collectionPersister();
    assertEquals("programnotificationtemplate_deliverychannel", deliveryChannels.getTableName());
    assertArrayEquals(
        new String[] {"programnotificationtemplatedeliverychannelid"},
        deliveryChannels.getKeyColumnNames());
    assertArrayEquals(new String[] {"deliverychannel"}, deliveryChannels.getElementColumnNames());
    assertTrue(deliveryChannels.isLazy());
  }

  @Test
  void shouldGenerateIdsFromHibernateSequenceWithoutPooling() {
    SequenceStyleGenerator generator =
        assertInstanceOf(SequenceStyleGenerator.class, persister().getIdentifierGenerator());

    assertEquals(
        "hibernate_sequence",
        generator.getDatabaseStructure().getPhysicalName().getObjectName().getText());
    assertEquals(1, generator.getDatabaseStructure().getIncrementSize());
    assertInstanceOf(NoopOptimizer.class, generator.getOptimizer());
  }

  @Test
  void shouldMapNullabilityTextTypeLazinessAndNoCache() {
    AbstractEntityPersister persister = persister();

    for (String property :
        List.of("uid", "created", "lastUpdated", "name", "messageTemplate", "sendRepeatable")) {
      assertFalse(isNullable(property), property + " is mapped nullable");
    }
    for (String property :
        List.of(
            "code",
            "lastUpdatedBy",
            "relativeScheduledDays",
            "recipientUserGroup",
            "recipientProgramAttribute",
            "recipientDataElement",
            "subjectTemplate",
            "notifyParentOrganisationUnitOnly",
            "notifyUsersInHierarchyOnly",
            "notificationTrigger",
            "notificationRecipient",
            "translations")) {
      assertTrue(isNullable(property), property + " is mapped not-null");
    }
    assertInstanceOf(TextType.class, persister.getPropertyType("messageTemplate"));
    assertManyToOneLazy("lastUpdatedBy", User.class);
    assertManyToOneLazy("recipientUserGroup", UserGroup.class);
    assertManyToOneLazy("recipientProgramAttribute", TrackedEntityAttribute.class);
    assertManyToOneLazy("recipientDataElement", DataElement.class);
    assertFalse(
        persister
            .getPropertyUpdateability()[
            persister.getEntityMetamodel().getPropertyIndex("created")]);
    assertFalse(persister.canWriteToCache());
  }

  @Test
  void shouldWriteAndReadTemplateColumns() {
    User admin = getAdminUser();
    UserGroup userGroup = createUserGroup('A', Set.of());
    manager.save(userGroup);
    TrackedEntityAttribute attribute = createTrackedEntityAttribute('A');
    manager.save(attribute);
    DataElement dataElement = createDataElement('A');
    manager.save(dataElement);
    ProgramNotificationTemplate template =
        createProgramNotificationTemplate(
            "Template A",
            -3,
            NotificationTrigger.SCHEDULED_DAYS_DUE_DATE,
            ProgramNotificationRecipient.USER_GROUP);
    template.setCode("TEMPLATE_A");
    template.setSubjectTemplate("Subject A");
    template.setMessageTemplate("Message ".repeat(100));
    template.setRecipientUserGroup(userGroup);
    template.setRecipientProgramAttribute(attribute);
    template.setRecipientDataElement(dataElement);
    template.setNotifyUsersInHierarchyOnly(true);
    template.setNotifyParentOrganisationUnitOnly(false);
    template.setSendRepeatable(true);
    template.setLastUpdatedBy(admin);
    template.setDeliveryChannels(new HashSet<>(Set.of(DeliveryChannel.EMAIL)));
    template.setTranslations(
        new HashSet<>(Set.of(new Translation(Locale.FRENCH, "SUBJECT_TEMPLATE", "Sujet A"))));
    store.save(template);
    entityManager.flush();

    Map<String, Object> row =
        jdbcTemplate.queryForMap(
            "select uid, code, name, relativescheduleddays, usergroupid, trackedentityattributeid,"
                + " dataelementid, subjecttemplate, messagetemplate,"
                + " notifyparentorganisationunitonly, notifyusersinhierarchyonly, sendrepeatable,"
                + " notificationtrigger, notificationrecipienttype, lastupdatedby,"
                + " translations::text as translations"
                + " from programnotificationtemplate where programnotificationtemplateid = ?",
            template.getId());
    assertEquals(template.getUid(), row.get("uid"));
    assertEquals("TEMPLATE_A", row.get("code"));
    assertEquals("Template A", row.get("name"));
    assertEquals(-3, row.get("relativescheduleddays"));
    assertEquals(userGroup.getId(), ((Number) row.get("usergroupid")).longValue());
    assertEquals(attribute.getId(), ((Number) row.get("trackedentityattributeid")).longValue());
    assertEquals(dataElement.getId(), ((Number) row.get("dataelementid")).longValue());
    assertEquals("Subject A", row.get("subjecttemplate"));
    assertEquals("Message ".repeat(100), row.get("messagetemplate"));
    assertFalse((Boolean) row.get("notifyparentorganisationunitonly"));
    assertTrue((Boolean) row.get("notifyusersinhierarchyonly"));
    assertTrue((Boolean) row.get("sendrepeatable"));
    assertEquals("SCHEDULED_DAYS_DUE_DATE", row.get("notificationtrigger"));
    assertEquals("USER_GROUP", row.get("notificationrecipienttype"));
    assertEquals(admin.getId(), ((Number) row.get("lastupdatedby")).longValue());
    assertEquals(
        "[{\"value\": \"Sujet A\", \"locale\": \"fr\", \"property\": \"SUBJECT_TEMPLATE\"}]",
        row.get("translations"));
    assertEquals(List.of("EMAIL"), deliveryChannelRows(template));

    ProgramNotificationTemplate loaded = reload(template);
    assertEquals("TEMPLATE_A", loaded.getCode());
    assertEquals("Template A", loaded.getName());
    assertEquals(-3, loaded.getRelativeScheduledDays());
    assertEquals(userGroup.getUid(), loaded.getRecipientUserGroup().getUid());
    assertEquals(attribute.getUid(), loaded.getRecipientProgramAttribute().getUid());
    assertEquals(dataElement.getUid(), loaded.getRecipientDataElement().getUid());
    assertEquals("Subject A", loaded.getSubjectTemplate());
    assertEquals("Message ".repeat(100), loaded.getMessageTemplate());
    assertFalse(loaded.getNotifyParentOrganisationUnitOnly());
    assertTrue(loaded.getNotifyUsersInHierarchyOnly());
    assertTrue(loaded.isSendRepeatable());
    assertEquals(NotificationTrigger.SCHEDULED_DAYS_DUE_DATE, loaded.getNotificationTrigger());
    assertEquals(ProgramNotificationRecipient.USER_GROUP, loaded.getNotificationRecipient());
    assertEquals(admin.getUid(), loaded.getLastUpdatedBy().getUid());
    assertEquals(Set.of(DeliveryChannel.EMAIL), loaded.getDeliveryChannels());
    assertEquals(
        Set.of(new Translation(Locale.FRENCH, "SUBJECT_TEMPLATE", "Sujet A")),
        loaded.getTranslations());
  }

  @Test
  void shouldReplaceDeliveryChannelRowsAndDeleteThemWithTemplate() {
    ProgramNotificationTemplate template = newTemplate("Template B");
    template.setDeliveryChannels(new HashSet<>(Set.of(DeliveryChannel.SMS)));
    store.save(template);
    entityManager.flush();

    ProgramNotificationTemplate loaded = reload(template);
    loaded.getDeliveryChannels().remove(DeliveryChannel.SMS);
    loaded.getDeliveryChannels().add(DeliveryChannel.EMAIL);
    loaded.getDeliveryChannels().add(DeliveryChannel.HTTP);
    store.update(loaded);
    entityManager.flush();

    assertEquals(List.of("EMAIL", "HTTP"), deliveryChannelRows(template));

    store.delete(loaded);
    entityManager.flush();

    assertEquals(List.of(), deliveryChannelRows(template));
  }

  @Test
  void shouldLoadNullTranslationsColumnAsEmptyTranslations() {
    ProgramNotificationTemplate template = newTemplate("Template C");
    store.save(template);
    entityManager.flush();
    jdbcTemplate.update(
        "update programnotificationtemplate set translations = null"
            + " where programnotificationtemplateid = ?",
        template.getId());

    ProgramNotificationTemplate loaded = reload(template);

    assertTrue(loaded.getTranslations().isEmpty());
    assertEquals("Template C", loaded.getDisplayName());
    assertEquals("Subject", loaded.getDisplaySubjectTemplate());
    assertEquals("Message", loaded.getDisplayMessageTemplate());
  }

  @Test
  void shouldEqualUninitializedProxyOfSameTemplate() {
    ProgramNotificationTemplate template = newTemplate("Template D");
    template.setCode("TEMPLATE_D");
    store.save(template);
    entityManager.flush();
    clearSession();

    ProgramNotificationTemplate proxy =
        entityManager.getReference(ProgramNotificationTemplate.class, template.getId());

    assertFalse(Hibernate.isInitialized(proxy));
    assertEquals(proxy, template);
    assertEquals(template, proxy);
    assertEquals(template.hashCode(), proxy.hashCode());
  }

  @Test
  void shouldFindTemplatesByRecipientDataElementWithHql() {
    DataElement dataElementA = createDataElement('B');
    DataElement dataElementB = createDataElement('C');
    manager.save(dataElementA);
    manager.save(dataElementB);
    ProgramNotificationTemplate templateA = newTemplate("Template E");
    templateA.setRecipientDataElement(dataElementA);
    ProgramNotificationTemplate templateB = newTemplate("Template F");
    templateB.setRecipientDataElement(dataElementB);
    store.save(templateA);
    store.save(templateB);
    store.save(newTemplate("Template G"));

    assertEquals(List.of(templateA), store.getByDataElement(List.of(dataElementA)));
  }

  @Test
  void shouldReadTemplatesOfProgramAndStageThroughTheNativeQueries() {
    Program program = createProgram('H');
    manager.save(program);
    ProgramStage stage = createProgramStage('H', program);
    manager.save(stage);
    ProgramNotificationTemplate programTemplate = newTemplate("Template H");
    ProgramNotificationTemplate stageTemplate = newTemplate("Template I");
    programTemplate.setDeliveryChannels(new HashSet<>(Set.of(DeliveryChannel.SMS)));
    store.save(programTemplate);
    store.save(stageTemplate);
    program.getNotificationTemplates().add(programTemplate);
    stage.getNotificationTemplates().add(stageTemplate);
    manager.update(program);
    manager.update(stage);
    entityManager.flush();
    clearSession();

    ProgramNotificationTemplateQueryParams programParams =
        ProgramNotificationTemplateQueryParams.builder().program(program).build();
    ProgramNotificationTemplateQueryParams stageParams =
        ProgramNotificationTemplateQueryParams.builder().programStage(stage).build();

    List<ProgramNotificationTemplate> programTemplates =
        store.getProgramNotificationTemplates(programParams);
    assertEquals(List.of(programTemplate), programTemplates);
    assertEquals(Set.of(DeliveryChannel.SMS), programTemplates.get(0).getDeliveryChannels());
    assertEquals("Template H", programTemplates.get(0).getName());
    assertEquals(1, store.countProgramNotificationTemplates(programParams));
    assertEquals(List.of(stageTemplate), store.getProgramNotificationTemplates(stageParams));
    assertEquals(1, store.countProgramNotificationTemplates(stageParams));
  }

  @Test
  void shouldDeleteTemplatesRemovedFromTheirProgramStage() {
    Program program = createProgram('J');
    manager.save(program);
    ProgramStage stage = createProgramStage('J', program);
    manager.save(stage);
    ProgramNotificationTemplate kept = newTemplate("Template J");
    ProgramNotificationTemplate removed = newTemplate("Template K");
    store.save(kept);
    store.save(removed);
    stage.getNotificationTemplates().add(kept);
    stage.getNotificationTemplates().add(removed);
    manager.update(stage);
    entityManager.flush();
    assertEquals(stage.getId(), programStageIdOf(kept));

    stage.getNotificationTemplates().remove(removed);
    manager.update(stage);
    entityManager.flush();
    clearSession();

    assertEquals(
        Set.of(kept), manager.get(ProgramStage.class, stage.getUid()).getNotificationTemplates());
    assertEquals(
        0,
        jdbcTemplate.queryForObject(
            "select count(*) from programnotificationtemplate where programnotificationtemplateid = ?",
            Integer.class,
            removed.getId()));
  }

  private ProgramNotificationTemplate newTemplate(String name) {
    return createProgramNotificationTemplate(
        name, 0, NotificationTrigger.COMPLETION, ProgramNotificationRecipient.USER_GROUP);
  }

  private ProgramNotificationTemplate reload(ProgramNotificationTemplate template) {
    entityManager.flush();
    clearSession();
    return store.get(template.getId());
  }

  private Long programStageIdOf(ProgramNotificationTemplate template) {
    return jdbcTemplate.queryForObject(
        "select programstageid from programnotificationtemplate"
            + " where programnotificationtemplateid = ?",
        Long.class,
        template.getId());
  }

  private List<String> deliveryChannelRows(ProgramNotificationTemplate template) {
    return jdbcTemplate.queryForList(
        "select deliverychannel from programnotificationtemplate_deliverychannel"
            + " where programnotificationtemplatedeliverychannelid = ? order by deliverychannel",
        String.class,
        template.getId());
  }

  private void assertManyToOneLazy(String property, Class<?> target) {
    ManyToOneType type =
        assertInstanceOf(ManyToOneType.class, persister().getPropertyType(property));
    assertEquals(target.getName(), type.getAssociatedEntityName(), property);
    assertFalse(type.isEager(null), property + " is eager");
  }

  private boolean isNullable(String property) {
    AbstractEntityPersister persister = persister();
    return persister
        .getPropertyNullability()[persister.getEntityMetamodel().getPropertyIndex(property)];
  }

  private AbstractEntityPersister persister() {
    return (AbstractEntityPersister)
        sessionFactory().getMetamodel().entityPersister(ProgramNotificationTemplate.class);
  }

  private AbstractCollectionPersister collectionPersister() {
    return (AbstractCollectionPersister)
        sessionFactory()
            .getMetamodel()
            .collectionPersister(ProgramNotificationTemplate.class.getName() + ".deliveryChannels");
  }

  private SessionFactoryImplementor sessionFactory() {
    return entityManagerFactory.unwrap(SessionFactoryImplementor.class);
  }
}
