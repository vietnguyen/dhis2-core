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
package org.hisp.dhis.datavalue;

import static org.hisp.dhis.common.input.InputUtils.decodeInput;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManagerFactory;
import java.sql.Timestamp;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.id.enhanced.NoopOptimizer;
import org.hibernate.id.enhanced.SequenceStyleGenerator;
import org.hibernate.persister.entity.EntityPersister;
import org.hibernate.type.ManyToOneType;
import org.hisp.dhis.category.CategoryOptionCombo;
import org.hisp.dhis.category.CategoryService;
import org.hisp.dhis.common.IdentifiableObjectManager;
import org.hisp.dhis.common.UID;
import org.hisp.dhis.dataelement.DataElement;
import org.hisp.dhis.organisationunit.OrganisationUnit;
import org.hisp.dhis.period.Period;
import org.hisp.dhis.period.PeriodService;
import org.hisp.dhis.test.integration.PostgresIntegrationTestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class DataValueChangelogMappingTest extends PostgresIntegrationTestBase {

  private static final List<String> REFERENCES =
      List.of(
          "dataElement",
          "period",
          "organisationUnit",
          "categoryOptionCombo",
          "attributeOptionCombo");

  @Autowired private DataValueChangelogStore dataValueChangelogStore;

  @Autowired private IdentifiableObjectManager manager;

  @Autowired private PeriodService periodService;

  @Autowired private CategoryService categoryService;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Autowired private EntityManagerFactory entityManagerFactory;

  private DataElement dataElement;

  private Period period;

  private OrganisationUnit organisationUnit;

  private CategoryOptionCombo categoryOptionCombo;

  private CategoryOptionCombo attributeOptionCombo;

  @BeforeEach
  void setUp() {
    dataElement = createDataElement('A');
    manager.save(dataElement);
    period = createPeriod("202401");
    periodService.addPeriod(period);
    organisationUnit = createOrganisationUnit('A');
    manager.save(organisationUnit);
    categoryOptionCombo = createCategoryOptionCombo('C');
    categoryOptionCombo.setCategoryCombo(categoryService.getDefaultCategoryCombo());
    categoryService.addCategoryOptionCombo(categoryOptionCombo);
    attributeOptionCombo = categoryService.getDefaultCategoryOptionCombo();
  }

  @Test
  @DisplayName(
      "the id is generated from datavalueaudit_sequence with increment 1 and no pooled optimizer")
  void testIdGeneratorUsesDataValueAuditSequence() {
    SequenceStyleGenerator generator =
        assertInstanceOf(SequenceStyleGenerator.class, persister().getIdentifierGenerator());

    assertEquals(
        "datavalueaudit_sequence",
        generator.getDatabaseStructure().getPhysicalName().getObjectName().getText());
    assertEquals(1, generator.getDatabaseStructure().getIncrementSize());
    assertInstanceOf(NoopOptimizer.class, generator.getOptimizer());
  }

  @Test
  @DisplayName("a saved change log row takes its id from datavalueaudit_sequence")
  void testSaveTakesIdFromDataValueAuditSequence() {
    DataValueChangelog changelog = saveChangelog("12", DataValueChangelogType.UPDATE);

    assertEquals(
        jdbcTemplate.queryForObject("select last_value from datavalueaudit_sequence", Long.class),
        changelog.getId());
  }

  @Test
  @DisplayName("every mapped property is written to its column and read back, the type by name")
  void testColumnsRoundTrip() {
    DataValueChangelog changelog = saveChangelog("41", DataValueChangelogType.DELETE);
    entityManager.flush();

    Map<String, Object> row =
        jdbcTemplate.queryForMap(
            "select dataelementid, periodid, organisationunitid, categoryoptioncomboid,"
                + " attributeoptioncomboid, value, created, modifiedby, audittype"
                + " from datavalueaudit where datavalueauditid = ?",
            changelog.getId());
    Timestamp created = (Timestamp) row.remove("created");
    assertEquals(changelog.getCreated().getTime(), created.getTime());
    Map<String, Object> expected = new HashMap<>();
    expected.put("dataelementid", dataElement.getId());
    expected.put("periodid", period.getId());
    expected.put("organisationunitid", organisationUnit.getId());
    expected.put("categoryoptioncomboid", categoryOptionCombo.getId());
    expected.put("attributeoptioncomboid", attributeOptionCombo.getId());
    expected.put("value", "41");
    expected.put("modifiedby", "admin");
    expected.put("audittype", "DELETE");
    assertEquals(expected, row);

    clearSession();

    DataValueChangelog reloaded = entityManager.find(DataValueChangelog.class, changelog.getId());
    assertReadBack(reloaded, "41", DataValueChangelogType.DELETE);
    assertEquals(created.getTime(), reloaded.getCreated().getTime());
  }

  @Test
  @DisplayName("the store's native change log query maps its rows to the entity")
  void testStoreNativeQueryMapsRows() {
    saveChangelog("7", DataValueChangelogType.UPDATE);
    entityManager.flush();
    clearSession();

    List<DataValueChangelog> entries =
        dataValueChangelogStore.getEntries(
            decodeInput(
                DataValueChangelogQueryParams.class, Map.of("de", UID.of(dataElement.getUid()))));

    assertEquals(1, entries.size());
    assertReadBack(entries.get(0), "7", DataValueChangelogType.UPDATE);
  }

  @Test
  @DisplayName("an HQL bulk update by entity name moves rows to another org unit")
  void testHqlBulkUpdateByEntityName() {
    DataValueChangelog changelog = saveChangelog("3", DataValueChangelogType.UPDATE);
    OrganisationUnit target = createOrganisationUnit('B');
    manager.save(target);
    entityManager.flush();

    int updated =
        entityManager
            .createQuery(
                "update DataValueChangelog e set e.organisationUnit = :target"
                    + " where e.organisationUnit = :source")
            .setParameter("source", organisationUnit)
            .setParameter("target", target)
            .executeUpdate();

    assertEquals(1, updated);
    assertEquals(
        target.getId(),
        jdbcTemplate.queryForObject(
            "select organisationunitid from datavalueaudit where datavalueauditid = ?",
            Long.class,
            changelog.getId()));
  }

  @Test
  @DisplayName("the five references and the type are not-null, value, created and modifiedBy not")
  void testNullability() {
    EntityPersister persister = persister();
    String[] names = persister.getPropertyNames();
    boolean[] nullable = persister.getPropertyNullability();

    Set<String> notNull =
        Set.of(
            "dataElement",
            "period",
            "organisationUnit",
            "categoryOptionCombo",
            "attributeOptionCombo",
            "type");
    assertEquals(
        Set.of(
            "dataElement",
            "period",
            "organisationUnit",
            "categoryOptionCombo",
            "attributeOptionCombo",
            "value",
            "created",
            "modifiedBy",
            "type"),
        Set.of(names));
    for (int i = 0; i < names.length; i++) {
      assertEquals(!notNull.contains(names[i]), nullable[i], names[i]);
    }
  }

  @Test
  @DisplayName("the five references are lazy")
  void testManyToOnesAreLazy() {
    EntityPersister persister = persister();

    for (String property : REFERENCES) {
      ManyToOneType type =
          assertInstanceOf(ManyToOneType.class, persister.getPropertyType(property));
      assertFalse(type.isEager(null), property);
    }
  }

  @Test
  @DisplayName("the entity is not second-level cached")
  void testEntityIsNotCached() {
    assertFalse(persister().canWriteToCache());
  }

  private DataValueChangelog saveChangelog(String value, DataValueChangelogType type) {
    DataValueChangelog changelog = new DataValueChangelog();
    changelog.setDataElement(dataElement);
    changelog.setPeriod(period);
    changelog.setOrganisationUnit(organisationUnit);
    changelog.setCategoryOptionCombo(categoryOptionCombo);
    changelog.setAttributeOptionCombo(attributeOptionCombo);
    changelog.setValue(value);
    changelog.setModifiedBy("admin");
    changelog.setCreated(new Date());
    changelog.setType(type);
    dataValueChangelogStore.save(changelog);
    return changelog;
  }

  private void assertReadBack(
      DataValueChangelog changelog, String value, DataValueChangelogType type) {
    assertEquals(dataElement.getUid(), changelog.getDataElement().getUid());
    assertEquals("202401", changelog.getPeriod().getIsoDate());
    assertEquals(organisationUnit.getUid(), changelog.getOrganisationUnit().getUid());
    assertEquals(categoryOptionCombo.getUid(), changelog.getCategoryOptionCombo().getUid());
    assertEquals(attributeOptionCombo.getUid(), changelog.getAttributeOptionCombo().getUid());
    assertEquals(value, changelog.getValue());
    assertEquals("admin", changelog.getModifiedBy());
    assertEquals(type, changelog.getType());
    assertTrue(changelog.getId() > 0);
  }

  private EntityPersister persister() {
    return entityManagerFactory
        .unwrap(SessionFactoryImplementor.class)
        .getMetamodel()
        .entityPersister(DataValueChangelog.class);
  }
}
