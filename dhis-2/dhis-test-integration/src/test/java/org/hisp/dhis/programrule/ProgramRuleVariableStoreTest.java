/*
 * Copyright (c) 2004-2024, University of Oslo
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
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManagerFactory;
import java.sql.Timestamp;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hibernate.Hibernate;
import org.hibernate.cache.spi.access.AccessType;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.id.enhanced.NoopOptimizer;
import org.hibernate.id.enhanced.SequenceStyleGenerator;
import org.hibernate.persister.entity.EntityPersister;
import org.hibernate.type.ManyToOneType;
import org.hisp.dhis.common.Locale;
import org.hisp.dhis.common.ValueType;
import org.hisp.dhis.dataelement.DataElement;
import org.hisp.dhis.dataelement.DataElementService;
import org.hisp.dhis.program.Program;
import org.hisp.dhis.program.ProgramStage;
import org.hisp.dhis.program.ProgramStageStore;
import org.hisp.dhis.program.ProgramStore;
import org.hisp.dhis.test.integration.PostgresIntegrationTestBase;
import org.hisp.dhis.trackedentity.TrackedEntityAttribute;
import org.hisp.dhis.trackedentity.TrackedEntityAttributeStore;
import org.hisp.dhis.translation.Translation;
import org.hisp.dhis.user.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@TestInstance(Lifecycle.PER_CLASS)
@Transactional
class ProgramRuleVariableStoreTest extends PostgresIntegrationTestBase {

  @Autowired private DataElementService dataElementService;
  @Autowired private ProgramRuleVariableStore programRuleVariableStore;
  @Autowired private ProgramStore programStore;
  @Autowired private ProgramStageStore programStageStore;
  @Autowired private TrackedEntityAttributeStore attributeStore;
  @Autowired private JdbcTemplate jdbcTemplate;
  @Autowired private EntityManagerFactory entityManagerFactory;

  @Test
  @DisplayName("retrieving Program Rule Variables by data element returns expected entries")
  void getProgramRuleVariablesByDataElementTest() {
    // given
    DataElement deA = createDataElementAndSave('A');
    DataElement deB = createDataElementAndSave('B');
    DataElement deC = createDataElementAndSave('C');

    Program program = createProgram('p');
    programStore.save(program);

    ProgramRuleVariable prv1 = createProgramRuleVariable('a', program);
    prv1.setDataElement(deA);
    ProgramRuleVariable prv2 = createProgramRuleVariable('b', program);
    prv2.setDataElement(deB);
    ProgramRuleVariable prv3 = createProgramRuleVariable('c', program);
    prv3.setDataElement(deC);
    ProgramRuleVariable prv4 = createProgramRuleVariable('d', program);

    programRuleVariableStore.save(prv1);
    programRuleVariableStore.save(prv2);
    programRuleVariableStore.save(prv3);
    programRuleVariableStore.save(prv4);

    // when
    List<ProgramRuleVariable> programRuleVariables =
        programRuleVariableStore.getByDataElement(List.of(deA, deB, deC));

    // then
    assertEquals(3, programRuleVariables.size());
    assertTrue(
        programRuleVariables.stream()
            .map(ProgramRuleVariable::getDataElement)
            .toList()
            .containsAll(List.of(deA, deB, deC)));
  }

  @Test
  @DisplayName(
      "retrieving Program Rule Variables by data element with empty list returns expected entries")
  void getProgramRuleVariablesByDataElementEmptyListTest() {
    // when
    List<ProgramRuleVariable> programRuleVariables =
        programRuleVariableStore.getByDataElement(List.of());

    // then
    assertTrue(programRuleVariables.isEmpty());
  }

  @Test
  @DisplayName("variables are found by program, and by program and data element")
  void testGetByProgramAndDataElement() {
    DataElement dataElement = createDataElementAndSave('E');
    Program programA = createProgram('E');
    Program programB = createProgram('F');
    programStore.save(programA);
    programStore.save(programB);
    ProgramRuleVariable withDataElement = createProgramRuleVariable('e', programA);
    withDataElement.setDataElement(dataElement);
    ProgramRuleVariable withoutDataElement = createProgramRuleVariable('f', programA);
    ProgramRuleVariable otherProgram = createProgramRuleVariable('g', programB);
    otherProgram.setDataElement(dataElement);
    programRuleVariableStore.save(withDataElement);
    programRuleVariableStore.save(withoutDataElement);
    programRuleVariableStore.save(otherProgram);

    assertEquals(
        Set.of(withDataElement, withoutDataElement),
        Set.copyOf(programRuleVariableStore.get(programA)));
    assertEquals(
        List.of(withDataElement),
        programRuleVariableStore.getProgramVariables(programA, dataElement));
  }

  @Test
  @DisplayName(
      "the HQL queries find data element and attribute variables that lack their source object")
  void testVariablesWithoutSourceObject() {
    Program program = createProgram('H');
    programStore.save(program);
    TrackedEntityAttribute attribute = createTrackedEntityAttribute('H');
    attributeStore.save(attribute);
    ProgramRuleVariable dataElementMissing =
        createProgramRuleVariableWithSourceType(
            'h', program, ProgramRuleVariableSourceType.DATAELEMENT_CURRENT_EVENT, ValueType.TEXT);
    ProgramRuleVariable attributeMissing =
        createProgramRuleVariableWithSourceType(
            'i', program, ProgramRuleVariableSourceType.TEI_ATTRIBUTE, ValueType.TEXT);
    ProgramRuleVariable attributeSet = createProgramRuleVariableWithTEA('j', program, attribute);
    ProgramRuleVariable calculated =
        createProgramRuleVariableWithSourceType(
            'k', program, ProgramRuleVariableSourceType.CALCULATED_VALUE, ValueType.TEXT);
    programRuleVariableStore.save(dataElementMissing);
    programRuleVariableStore.save(attributeMissing);
    programRuleVariableStore.save(attributeSet);
    programRuleVariableStore.save(calculated);

    assertEquals(
        List.of(dataElementMissing), programRuleVariableStore.getVariablesWithNoDataElement());
    assertEquals(List.of(attributeMissing), programRuleVariableStore.getVariablesWithNoAttribute());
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
    Program program = createProgram('R');
    programStore.save(program);
    ProgramStage stage = createProgramStage('R', program);
    programStageStore.save(stage);
    DataElement dataElement = createDataElementAndSave('R');
    TrackedEntityAttribute attribute = createTrackedEntityAttribute('R');
    attributeStore.save(attribute);
    User user = getAdminUser();
    Date created = new Date(1_600_000_000_000L);
    Date lastUpdated = new Date(1_700_000_000_000L);
    ProgramRuleVariable variable =
        new ProgramRuleVariable(
            "Round trip variable",
            program,
            ProgramRuleVariableSourceType.DATAELEMENT_NEWEST_EVENT_PROGRAM_STAGE,
            attribute,
            dataElement,
            true,
            stage,
            ValueType.NUMBER);
    variable.setUid("prvRoundTr1");
    variable.setCode("PRV_ROUND_TRIP");
    variable.setCreated(created);
    variable.setLastUpdated(lastUpdated);
    variable.setLastUpdatedBy(user);
    variable.setTranslations(
        Set.of(new Translation(Locale.of("fr"), "NAME", "Variable aller-retour")));
    entityManager.persist(variable);
    entityManager.flush();

    Map<String, Object> row =
        jdbcTemplate.queryForMap(
            "select uid, code, created, lastupdated, lastupdatedby, name,"
                + " translations::text as translations, programid, sourcetype,"
                + " trackedentityattributeid, dataelementid, usecodeforoptionset, programstageid,"
                + " valuetype from programrulevariable where programrulevariableid = ?",
            variable.getId());
    assertEquals(
        Map.ofEntries(
            Map.entry("uid", "prvRoundTr1"),
            Map.entry("code", "PRV_ROUND_TRIP"),
            Map.entry("created", new Timestamp(created.getTime())),
            Map.entry("lastupdated", new Timestamp(lastUpdated.getTime())),
            Map.entry("lastupdatedby", user.getId()),
            Map.entry("name", "Round trip variable"),
            Map.entry(
                "translations",
                "[{\"value\": \"Variable aller-retour\", \"locale\": \"fr\", \"property\": \"NAME\"}]"),
            Map.entry("programid", program.getId()),
            Map.entry("sourcetype", "DATAELEMENT_NEWEST_EVENT_PROGRAM_STAGE"),
            Map.entry("trackedentityattributeid", attribute.getId()),
            Map.entry("dataelementid", dataElement.getId()),
            Map.entry("usecodeforoptionset", true),
            Map.entry("programstageid", stage.getId()),
            Map.entry("valuetype", "NUMBER")),
        row);

    clearSessionAndSecondLevelCache();

    ProgramRuleVariable reloaded = entityManager.find(ProgramRuleVariable.class, variable.getId());
    assertEquals("prvRoundTr1", reloaded.getUid());
    assertEquals("PRV_ROUND_TRIP", reloaded.getCode());
    assertEquals(created.getTime(), reloaded.getCreated().getTime());
    assertEquals(lastUpdated.getTime(), reloaded.getLastUpdated().getTime());
    assertEquals(user.getUid(), reloaded.getLastUpdatedBy().getUid());
    assertEquals("Round trip variable", reloaded.getName());
    assertEquals(
        Set.of(new Translation(Locale.of("fr"), "NAME", "Variable aller-retour")),
        reloaded.getTranslations());
    assertEquals(program.getUid(), reloaded.getProgram().getUid());
    assertEquals(
        ProgramRuleVariableSourceType.DATAELEMENT_NEWEST_EVENT_PROGRAM_STAGE,
        reloaded.getSourceType());
    assertEquals(attribute.getUid(), reloaded.getAttribute().getUid());
    assertEquals(dataElement.getUid(), reloaded.getDataElement().getUid());
    assertTrue(reloaded.getUseCodeForOptionSet());
    assertEquals(stage.getUid(), reloaded.getProgramStage().getUid());
    assertEquals(ValueType.NUMBER, reloaded.getValueType());
  }

  @Test
  @DisplayName("a NULL translations column is read as no translations")
  void testNullTranslationsColumnIsReadAsEmpty() {
    Program program = createProgram('N');
    programStore.save(program);
    ProgramRuleVariable variable = createProgramRuleVariable('n', program);
    programRuleVariableStore.save(variable);
    entityManager.flush();

    jdbcTemplate.update(
        "update programrulevariable set translations = null where programrulevariableid = ?",
        variable.getId());
    clearSessionAndSecondLevelCache();

    ProgramRuleVariable reloaded = entityManager.find(ProgramRuleVariable.class, variable.getId());
    assertEquals(Set.of(), reloaded.getTranslations());
    assertEquals(variable.getName(), reloaded.getDisplayName());
  }

  @Test
  @DisplayName(
      "uid, created, lastUpdated, name, program, sourceType and valueType are mapped not-null,"
          + " the other properties not")
  void testNullability() {
    EntityPersister persister = persister();
    boolean[] nullable = persister.getPropertyNullability();

    List<String> notNull =
        List.of("uid", "created", "lastUpdated", "name", "program", "sourceType", "valueType");
    List<String> nullableProperties =
        List.of(
            "code",
            "lastUpdatedBy",
            "translations",
            "attribute",
            "dataElement",
            "useCodeForOptionSet",
            "programStage");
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
        List.of("program", "attribute", "dataElement", "programStage", "lastUpdatedBy")) {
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
  @DisplayName("an uninitialized proxy equals the loaded variable with the same identity")
  void testProxyEqualsLoadedVariable() {
    Program program = createProgram('P');
    programStore.save(program);
    ProgramRuleVariable variable = createProgramRuleVariable('p', program);
    variable.setCode("PRV_PROXY");
    programRuleVariableStore.save(variable);
    entityManager.flush();
    clearSessionAndSecondLevelCache();

    ProgramRuleVariable proxy =
        entityManager.getReference(ProgramRuleVariable.class, variable.getId());
    assertFalse(Hibernate.isInitialized(proxy));

    assertEquals(proxy, variable);
    assertEquals(variable, proxy);
    assertEquals(variable.hashCode(), proxy.hashCode());
  }

  @Test
  @DisplayName("a program loads its variables through the inverse program reference")
  void testProgramLoadsItsVariables() {
    Program program = createProgram('Q');
    programStore.save(program);
    ProgramRuleVariable variableA = createProgramRuleVariable('q', program);
    ProgramRuleVariable variableB = createProgramRuleVariable('r', program);
    programRuleVariableStore.save(variableA);
    programRuleVariableStore.save(variableB);
    entityManager.flush();
    clearSessionAndSecondLevelCache();

    Program loaded = programStore.get(program.getId());
    assertEquals(Set.of(variableA, variableB), loaded.getProgramRuleVariables());
  }

  private EntityPersister persister() {
    return entityManagerFactory
        .unwrap(SessionFactoryImplementor.class)
        .getMetamodel()
        .entityPersister(ProgramRuleVariable.class);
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
