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
package org.hisp.dhis.programrule;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManagerFactory;
import java.sql.Timestamp;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.hibernate.Hibernate;
import org.hibernate.cache.spi.access.AccessType;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.id.enhanced.NoopOptimizer;
import org.hibernate.id.enhanced.SequenceStyleGenerator;
import org.hibernate.persister.entity.EntityPersister;
import org.hibernate.type.CustomType;
import org.hibernate.type.ManyToOneType;
import org.hibernate.type.TextType;
import org.hisp.dhis.common.IdentifiableObjectManager;
import org.hisp.dhis.common.Locale;
import org.hisp.dhis.common.ValueType;
import org.hisp.dhis.dataelement.DataElement;
import org.hisp.dhis.dataelement.DataElementService;
import org.hisp.dhis.hibernate.jsonb.type.JsonProgramRuleEvaluationEnvironmentSetBinaryType;
import org.hisp.dhis.legend.LegendSet;
import org.hisp.dhis.option.Option;
import org.hisp.dhis.option.OptionGroup;
import org.hisp.dhis.option.OptionSet;
import org.hisp.dhis.program.Program;
import org.hisp.dhis.program.ProgramIndicator;
import org.hisp.dhis.program.ProgramService;
import org.hisp.dhis.program.ProgramStage;
import org.hisp.dhis.program.ProgramStageSection;
import org.hisp.dhis.program.notification.NotificationTrigger;
import org.hisp.dhis.program.notification.ProgramNotificationRecipient;
import org.hisp.dhis.program.notification.ProgramNotificationTemplate;
import org.hisp.dhis.program.notification.ProgramNotificationTemplateService;
import org.hisp.dhis.test.integration.PostgresIntegrationTestBase;
import org.hisp.dhis.trackedentity.TrackedEntityAttribute;
import org.hisp.dhis.translation.Translation;
import org.hisp.dhis.user.User;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@TestInstance(Lifecycle.PER_CLASS)
@Transactional
class ProgramRuleActionStoreTest extends PostgresIntegrationTestBase {

  private ProgramRule programRuleA;

  private DataElement dataElementA;

  private Program programA;

  @Autowired private ProgramRuleStore programRuleStore;

  @Autowired private DataElementService dataElementService;

  @Autowired private ProgramRuleActionStore actionStore;

  @Autowired private ProgramService programService;

  @Autowired private ProgramNotificationTemplateService programNotificationTemplateService;

  @Autowired private IdentifiableObjectManager manager;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Autowired private EntityManagerFactory entityManagerFactory;

  @BeforeAll
  void setUp() {
    programA = createProgram('A', null, null);
    programRuleA = createProgramRule('A', programA);
    dataElementA = createDataElement('A');
    programService.addProgram(programA);
    programRuleStore.save(programRuleA);
    dataElementService.addDataElement(dataElementA);
  }

  @Test
  void testWhenFilerIsEmptySpace() {
    ProgramRuleAction actionA =
        new ProgramRuleAction(
            "ActionA",
            programRuleA,
            ProgramRuleActionType.HIDEFIELD,
            dataElementA,
            null,
            null,
            null,
            null,
            null,
            "$myvar",
            "true",
            null,
            null);
    ProgramRuleAction actionB =
        new ProgramRuleAction(
            "ActionB",
            programRuleA,
            ProgramRuleActionType.SHOWERROR,
            null,
            null,
            null,
            null,
            null,
            "con",
            "Hello",
            "$placeofliving",
            null,
            null);
    ProgramRuleAction actionC =
        new ProgramRuleAction(
            "ActionC",
            programRuleA,
            ProgramRuleActionType.HIDESECTION,
            null,
            null,
            null,
            null,
            null,
            "con",
            "Hello",
            "$placeofliving",
            null,
            null);
    actionStore.save(actionA);
    actionStore.save(actionB);
    actionStore.save(actionC);
    assertTrue(
        actionStore.getMalFormedRuleActionsByType(ProgramRuleActionType.SHOWERROR).isEmpty());
    assertTrue(
        actionStore
            .getMalFormedRuleActionsByType(ProgramRuleActionType.HIDESECTION)
            .contains(actionC));
  }

  @Test
  void testGetProgramActionsWithNoNotification() {
    ProgramRuleAction actionA =
        new ProgramRuleAction(
            "ActionA",
            programRuleA,
            ProgramRuleActionType.SENDMESSAGE,
            null,
            null,
            null,
            null,
            null,
            null,
            "$myvar",
            "true",
            null,
            null);
    ProgramRuleAction actionB =
        new ProgramRuleAction(
            "ActionB",
            programRuleA,
            ProgramRuleActionType.SENDMESSAGE,
            null,
            null,
            null,
            null,
            null,
            "con",
            "Hello",
            "$placeofliving",
            null,
            null);

    ProgramNotificationTemplate pnt =
        createProgramNotificationTemplate(
            "test123",
            3,
            NotificationTrigger.PROGRAM_RULE,
            ProgramNotificationRecipient.USER_GROUP);

    programNotificationTemplateService.save(pnt);

    actionA.setNotificationTemplate(pnt);
    actionStore.save(actionA);
    actionStore.save(actionB);
    assertEquals(1, actionStore.getProgramActionsWithNoNotification().size());
    assertTrue(actionStore.getProgramActionsWithNoNotification().contains(actionB));
  }

  @Test
  void testGetProgramActionsWithNoDataObject() {
    ProgramRuleAction actionA =
        new ProgramRuleAction(
            "ActionA",
            programRuleA,
            ProgramRuleActionType.HIDEFIELD,
            dataElementA,
            null,
            null,
            null,
            null,
            null,
            "$myvar",
            "true",
            null,
            null);
    ProgramRuleAction actionB =
        new ProgramRuleAction(
            "ActionB",
            programRuleA,
            ProgramRuleActionType.HIDEFIELD,
            null,
            null,
            null,
            null,
            null,
            "con",
            "Hello",
            "$placeofliving",
            null,
            null);
    actionStore.save(actionA);
    actionStore.save(actionB);
    assertEquals(1, actionStore.getProgramActionsWithNoDataObject().size());
    assertTrue(actionStore.getProgramActionsWithNoDataObject().contains(actionB));
  }

  @Test
  @DisplayName("retrieving Program Rule Actions by data element returns expected entries")
  void getProgramRuleVariablesByDataElementTest() {
    // given
    DataElement deX = createDataElementAndSave('x');
    DataElement deY = createDataElementAndSave('y');
    DataElement deZ = createDataElementAndSave('z');

    ProgramRuleAction pra1 = createProgramRuleAction('a');
    pra1.setDataElement(deX);
    ProgramRuleAction pra2 = createProgramRuleAction('b');
    pra2.setDataElement(deY);
    ProgramRuleAction pra3 = createProgramRuleAction('c');
    pra3.setDataElement(deZ);
    ProgramRuleAction pra4 = createProgramRuleAction('d');

    actionStore.save(pra1);
    actionStore.save(pra2);
    actionStore.save(pra3);
    actionStore.save(pra4);

    // when
    List<ProgramRuleAction> programRuleActions =
        actionStore.getByDataElement(List.of(deX, deY, deZ));

    // then
    assertEquals(3, programRuleActions.size());
    assertTrue(
        programRuleActions.stream()
            .map(ProgramRuleAction::getDataElement)
            .toList()
            .containsAll(List.of(deX, deY, deZ)));
  }

  @Test
  @DisplayName("the HQL query finds the program stages of schedule event actions")
  void testGetProgramStagesUsedInScheduleEventActions() {
    ProgramStage stage = createProgramStage('S', programA);
    manager.save(stage);
    ProgramStage otherStage = createProgramStage('T', programA);
    manager.save(otherStage);
    ProgramRuleAction scheduleEvent = createProgramRuleAction('s', programRuleA);
    scheduleEvent.setProgramRuleActionType(ProgramRuleActionType.SCHEDULEEVENT);
    scheduleEvent.setProgramStage(stage);
    ProgramRuleAction hideStage = createProgramRuleAction('t', programRuleA);
    hideStage.setProgramRuleActionType(ProgramRuleActionType.HIDEPROGRAMSTAGE);
    hideStage.setProgramStage(otherStage);
    actionStore.save(scheduleEvent);
    actionStore.save(hideStage);

    assertEquals(
        List.of(stage.getUid()),
        actionStore.getProgramStagesUsedInScheduleEventActions(
            ProgramRuleActionType.SCHEDULEEVENT));
  }

  @Test
  @DisplayName(
      "the id is generated from hibernate_sequence with increment 1 and no pooled optimizer")
  void testIdGeneratorUsesHibernateSequence() {
    SequenceStyleGenerator generator =
        assertInstanceOf(SequenceStyleGenerator.class, persister().getIdentifierGenerator());

    assertEquals(
        "hibernate_sequence",
        generator.getDatabaseStructure().getPhysicalName().getObjectName().getText());
    assertEquals(1, generator.getDatabaseStructure().getIncrementSize());
    assertInstanceOf(NoopOptimizer.class, generator.getOptimizer());
  }

  @Test
  @DisplayName("every mapped property is written to its column and read back")
  void testColumnsRoundTrip() {
    References refs = createAndSaveReferences('R');
    User user = getAdminUser();
    Date created = new Date(1_600_000_000_000L);
    Date lastUpdated = new Date(1_700_000_000_000L);
    ProgramRuleAction action =
        new ProgramRuleAction(
            "Round trip action",
            programRuleA,
            ProgramRuleActionType.DISPLAYKEYVALUEPAIR,
            refs.dataElement(),
            refs.attribute(),
            refs.section(),
            refs.stage(),
            refs.indicator(),
            "feedback",
            "Content text",
            "#{data} + 1",
            refs.option(),
            refs.optionGroup(),
            ProgramRuleActionEvaluationTime.ON_COMPLETE,
            Set.of(ProgramRuleActionEvaluationEnvironment.WEB));
    action.setUid("praRoundTr1");
    action.setCode("PRA_ROUND_TRIP");
    action.setCreated(created);
    action.setLastUpdated(lastUpdated);
    action.setLastUpdatedBy(user);
    action.setNotificationTemplate(refs.template());
    action.setLegendSet(refs.legendSet());
    action.setPriority(7);
    action.setTranslations(Set.of(new Translation(Locale.of("fr"), "CONTENT", "Texte")));
    entityManager.persist(action);
    entityManager.flush();

    Map<String, Object> row =
        jdbcTemplate.queryForMap(
            "select uid, code, created, lastupdated, lastupdatedby, programruleid, actiontype,"
                + " dataelementid, trackedentityattributeid, programindicatorid,"
                + " programstagesectionid, programstageid, notificationtemplateid, optionid,"
                + " optiongroupid, location, content, data, evaluationtime,"
                + " environments::text as environments, translations::text as translations,"
                + " priority, legendsetid from programruleaction where programruleactionid = ?",
            action.getId());
    assertEquals(
        Map.ofEntries(
            Map.entry("uid", "praRoundTr1"),
            Map.entry("code", "PRA_ROUND_TRIP"),
            Map.entry("created", new Timestamp(created.getTime())),
            Map.entry("lastupdated", new Timestamp(lastUpdated.getTime())),
            Map.entry("lastupdatedby", user.getId()),
            Map.entry("programruleid", programRuleA.getId()),
            Map.entry("actiontype", "DISPLAYKEYVALUEPAIR"),
            Map.entry("dataelementid", refs.dataElement().getId()),
            Map.entry("trackedentityattributeid", refs.attribute().getId()),
            Map.entry("programindicatorid", refs.indicator().getId()),
            Map.entry("programstagesectionid", refs.section().getId()),
            Map.entry("programstageid", refs.stage().getId()),
            Map.entry("notificationtemplateid", refs.template().getId()),
            Map.entry("optionid", refs.option().getId()),
            Map.entry("optiongroupid", refs.optionGroup().getId()),
            Map.entry("location", "feedback"),
            Map.entry("content", "Content text"),
            Map.entry("data", "#{data} + 1"),
            Map.entry("evaluationtime", "ON_COMPLETE"),
            Map.entry("environments", "[\"WEB\"]"),
            Map.entry(
                "translations",
                "[{\"value\": \"Texte\", \"locale\": \"fr\", \"property\": \"CONTENT\"}]"),
            Map.entry("priority", 7),
            Map.entry("legendsetid", refs.legendSet().getId())),
        row);

    clearSessionAndSecondLevelCache();

    ProgramRuleAction reloaded = entityManager.find(ProgramRuleAction.class, action.getId());
    assertEquals("praRoundTr1", reloaded.getUid());
    assertEquals("PRA_ROUND_TRIP", reloaded.getCode());
    assertEquals(created.getTime(), reloaded.getCreated().getTime());
    assertEquals(lastUpdated.getTime(), reloaded.getLastUpdated().getTime());
    assertEquals(user.getUid(), reloaded.getLastUpdatedBy().getUid());
    assertEquals(programRuleA.getUid(), reloaded.getProgramRule().getUid());
    assertEquals(ProgramRuleActionType.DISPLAYKEYVALUEPAIR, reloaded.getProgramRuleActionType());
    assertEquals(refs.dataElement().getUid(), reloaded.getDataElement().getUid());
    assertEquals(refs.attribute().getUid(), reloaded.getAttribute().getUid());
    assertEquals(refs.indicator().getUid(), reloaded.getProgramIndicator().getUid());
    assertEquals(refs.section().getUid(), reloaded.getProgramStageSection().getUid());
    assertEquals(refs.stage().getUid(), reloaded.getProgramStage().getUid());
    assertEquals(refs.template().getUid(), reloaded.getTemplateUid());
    assertEquals(refs.option().getUid(), reloaded.getOption().getUid());
    assertEquals(refs.optionGroup().getUid(), reloaded.getOptionGroup().getUid());
    assertEquals("feedback", reloaded.getLocation());
    assertEquals("Content text", reloaded.getContent());
    assertEquals("#{data} + 1", reloaded.getData());
    assertEquals(
        ProgramRuleActionEvaluationTime.ON_COMPLETE, reloaded.getProgramRuleActionEvaluationTime());
    assertEquals(
        Set.of(ProgramRuleActionEvaluationEnvironment.WEB),
        reloaded.getProgramRuleActionEvaluationEnvironments());
    assertEquals(
        Set.of(new Translation(Locale.of("fr"), "CONTENT", "Texte")), reloaded.getTranslations());
    assertEquals(7, reloaded.getPriority());
    assertEquals(refs.legendSet().getUid(), reloaded.getLegendSet().getUid());
  }

  @Test
  @DisplayName("the name is kept in memory but not persisted")
  void testNameIsNotPersisted() {
    ProgramRuleAction action = createProgramRuleAction('n', programRuleA);
    actionStore.save(action);
    entityManager.flush();
    assertEquals("ProgramRuleActionn", action.getName());

    clearSessionAndSecondLevelCache();

    assertNull(entityManager.find(ProgramRuleAction.class, action.getId()).getName());
  }

  @Test
  @DisplayName("the default evaluation environments and evaluation time are stored and read back")
  void testDefaultEnvironmentsAndEvaluationTimeRoundTrip() {
    ProgramRuleAction action = createProgramRuleAction('e', programRuleA);
    actionStore.save(action);
    entityManager.flush();

    assertEquals(
        "ANDROID,WEB,ALWAYS",
        jdbcTemplate.queryForObject(
            "select string_agg(e, ',' order by e) || ',' || evaluationtime"
                + " from programruleaction, jsonb_array_elements_text(environments) e"
                + " where programruleactionid = ? group by evaluationtime",
            String.class,
            action.getId()));
    clearSessionAndSecondLevelCache();

    ProgramRuleAction reloaded = entityManager.find(ProgramRuleAction.class, action.getId());
    assertEquals(
        Set.of(
            ProgramRuleActionEvaluationEnvironment.WEB,
            ProgramRuleActionEvaluationEnvironment.ANDROID),
        reloaded.getProgramRuleActionEvaluationEnvironments());
    assertEquals(
        ProgramRuleActionEvaluationTime.ALWAYS, reloaded.getProgramRuleActionEvaluationTime());
  }

  @Test
  @DisplayName("a NULL translations column is read as no translations")
  void testNullTranslationsColumnIsReadAsEmpty() {
    ProgramRuleAction action = createProgramRuleAction('u', programRuleA);
    action.setContent("Shown content");
    actionStore.save(action);
    entityManager.flush();

    jdbcTemplate.update(
        "update programruleaction set translations = null where programruleactionid = ?",
        action.getId());
    clearSessionAndSecondLevelCache();

    ProgramRuleAction reloaded = entityManager.find(ProgramRuleAction.class, action.getId());
    assertEquals(Set.of(), reloaded.getTranslations());
    assertEquals("Shown content", reloaded.getDisplayContent());
  }

  @Test
  @DisplayName(
      "uid, created, lastUpdated, the action type and the evaluation time are mapped not-null,"
          + " the other properties not")
  void testNullability() {
    EntityPersister persister = persister();
    boolean[] nullable = persister.getPropertyNullability();

    List<String> notNull =
        List.of(
            "uid",
            "created",
            "lastUpdated",
            "programRuleActionType",
            "programRuleActionEvaluationTime");
    List<String> nullableProperties =
        List.of(
            "code",
            "lastUpdatedBy",
            "translations",
            "programRule",
            "dataElement",
            "attribute",
            "programIndicator",
            "programStageSection",
            "programStage",
            "notificationTemplate",
            "option",
            "optionGroup",
            "location",
            "content",
            "data",
            "programRuleActionEvaluationEnvironments",
            "priority",
            "legendSet");
    Set<String> mapped = new HashSet<>(notNull);
    mapped.addAll(nullableProperties);
    assertEquals(mapped, Set.of(persister.getPropertyNames()));
    for (String property : notNull) {
      assertFalse(nullable[propertyIndex(persister, property)], property);
    }
    for (String property : nullableProperties) {
      assertTrue(nullable[propertyIndex(persister, property)], property);
    }
  }

  @Test
  @DisplayName("content and data are text, the environments use the JSON set type")
  void testColumnTypes() {
    EntityPersister persister = persister();

    assertInstanceOf(TextType.class, persister.getPropertyType("content"));
    assertInstanceOf(TextType.class, persister.getPropertyType("data"));
    CustomType environments =
        assertInstanceOf(
            CustomType.class, persister.getPropertyType("programRuleActionEvaluationEnvironments"));
    assertInstanceOf(
        JsonProgramRuleEvaluationEnvironmentSetBinaryType.class, environments.getUserType());
  }

  @Test
  @DisplayName("created is not updatable, lastUpdated is")
  void testCreatedIsNotUpdatableAndLastUpdatedIs() {
    EntityPersister persister = persister();
    boolean[] updatable = persister.getPropertyUpdateability();

    assertFalse(updatable[propertyIndex(persister, "created")]);
    assertTrue(updatable[propertyIndex(persister, "lastUpdated")]);
  }

  @Test
  @DisplayName("every many-to-one reference is loaded lazily")
  void testManyToOnesAreLazy() {
    EntityPersister persister = persister();

    for (String property :
        List.of(
            "lastUpdatedBy",
            "programRule",
            "dataElement",
            "attribute",
            "programIndicator",
            "programStageSection",
            "programStage",
            "notificationTemplate",
            "option",
            "optionGroup",
            "legendSet")) {
      ManyToOneType type =
          assertInstanceOf(ManyToOneType.class, persister.getPropertyType(property));
      assertFalse(type.isEager(null), property);
    }
  }

  @Test
  @DisplayName("the entity is second-level cached read-write")
  void testEntityIsCachedReadWrite() {
    EntityPersister persister = persister();

    assertTrue(persister.canReadFromCache());
    assertEquals(AccessType.READ_WRITE, persister.getCacheAccessStrategy().getAccessType());
  }

  @Test
  @DisplayName("an uninitialized proxy equals the loaded action with the same identity")
  void testProxyEqualsLoadedAction() {
    ProgramRuleAction action = createProgramRuleAction('p', programRuleA);
    action.setName(null);
    action.setCode("PRA_PROXY");
    actionStore.save(action);
    entityManager.flush();
    clearSessionAndSecondLevelCache();

    ProgramRuleAction proxy = entityManager.getReference(ProgramRuleAction.class, action.getId());
    assertFalse(Hibernate.isInitialized(proxy));

    assertEquals(proxy, action);
    assertEquals(action, proxy);
    assertEquals(action.hashCode(), proxy.hashCode());
  }

  @Test
  @DisplayName("a program rule saves, loads and orphan-deletes its actions")
  void testProgramRuleOwnsItsActions() {
    ProgramRule rule = createProgramRule('O', programA);
    ProgramRuleAction kept = createProgramRuleAction('k');
    ProgramRuleAction removed = createProgramRuleAction('r');
    rule.getProgramRuleActions().add(kept);
    rule.getProgramRuleActions().add(removed);
    programRuleStore.save(rule);
    entityManager.flush();
    assertEquals(
        List.of(rule.getId(), rule.getId()),
        jdbcTemplate.queryForList(
            "select programruleid from programruleaction where uid in (?, ?)",
            Long.class,
            kept.getUid(),
            removed.getUid()));

    rule.getProgramRuleActions().remove(removed);
    entityManager.flush();
    clearSessionAndSecondLevelCache();

    ProgramRule loaded = programRuleStore.get(rule.getId());
    assertEquals(
        Set.of(kept.getUid()),
        loaded.getProgramRuleActions().stream()
            .map(ProgramRuleAction::getUid)
            .collect(Collectors.toSet()));
    assertNull(actionStore.getByUid(removed.getUid()));
  }

  private record References(
      DataElement dataElement,
      TrackedEntityAttribute attribute,
      ProgramStage stage,
      ProgramStageSection section,
      ProgramIndicator indicator,
      ProgramNotificationTemplate template,
      Option option,
      OptionGroup optionGroup,
      LegendSet legendSet) {}

  private References createAndSaveReferences(char c) {
    DataElement dataElement = createDataElementAndSave(c);
    TrackedEntityAttribute attribute = createTrackedEntityAttribute(c);
    manager.save(attribute);
    ProgramStage stage = createProgramStage(c, programA);
    manager.save(stage);
    ProgramStageSection section = createProgramStageSection(c, 1);
    section.setProgramStage(stage);
    manager.save(section);
    ProgramIndicator indicator = createProgramIndicator(c, programA, "1", null);
    manager.save(indicator);
    ProgramNotificationTemplate template =
        createProgramNotificationTemplate(
            "Template" + c,
            1,
            NotificationTrigger.PROGRAM_RULE,
            ProgramNotificationRecipient.USER_GROUP);
    manager.save(template);
    Option option = createOption(c);
    OptionSet optionSet = createOptionSet(c, option);
    optionSet.setValueType(ValueType.TEXT);
    manager.save(optionSet);
    OptionGroup optionGroup = new OptionGroup("OptionGroup" + c);
    optionGroup.setAutoFields();
    optionGroup.setShortName("OptionGroup" + c);
    optionGroup.setOptionSet(optionSet);
    optionGroup.addOption(option);
    manager.save(optionGroup);
    LegendSet legendSet = createLegendSet(c);
    manager.save(legendSet);
    return new References(
        dataElement,
        attribute,
        stage,
        section,
        indicator,
        template,
        option,
        optionGroup,
        legendSet);
  }

  private EntityPersister persister() {
    return entityManagerFactory
        .unwrap(SessionFactoryImplementor.class)
        .getMetamodel()
        .entityPersister(ProgramRuleAction.class);
  }

  private static int propertyIndex(EntityPersister persister, String property) {
    return List.of(persister.getPropertyNames()).indexOf(property);
  }

  /** Reloads must hit the database, not the second-level cache. */
  private void clearSessionAndSecondLevelCache() {
    clearSession();
    entityManagerFactory.getCache().evictAll();
  }

  private DataElement createDataElementAndSave(char c) {
    DataElement de = createDataElement(c);
    dataElementService.addDataElement(de);
    return de;
  }
}
