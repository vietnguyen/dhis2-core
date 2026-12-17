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
package org.hisp.dhis.datadimensionitem;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.hibernate.cache.spi.access.AccessType;
import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.id.enhanced.NoopOptimizer;
import org.hibernate.id.enhanced.SequenceStyleGenerator;
import org.hibernate.persister.entity.EntityPersister;
import org.hibernate.type.ComponentType;
import org.hibernate.type.ManyToOneType;
import org.hibernate.type.Type;
import org.hisp.dhis.category.Category;
import org.hisp.dhis.category.CategoryCombo;
import org.hisp.dhis.category.CategoryOption;
import org.hisp.dhis.category.CategoryOptionCombo;
import org.hisp.dhis.category.CategoryService;
import org.hisp.dhis.common.AnalyticalObjectStore;
import org.hisp.dhis.common.DataDimensionItem;
import org.hisp.dhis.common.DataDimensionItemType;
import org.hisp.dhis.common.IdentifiableObjectManager;
import org.hisp.dhis.common.ReportingRate;
import org.hisp.dhis.common.ReportingRateMetric;
import org.hisp.dhis.common.ValueType;
import org.hisp.dhis.dataelement.DataElement;
import org.hisp.dhis.dataelement.DataElementOperand;
import org.hisp.dhis.dataset.DataSet;
import org.hisp.dhis.expressiondimensionitem.ExpressionDimensionItem;
import org.hisp.dhis.indicator.Indicator;
import org.hisp.dhis.indicator.IndicatorType;
import org.hisp.dhis.option.Option;
import org.hisp.dhis.option.OptionSet;
import org.hisp.dhis.period.PeriodService;
import org.hisp.dhis.period.PeriodType;
import org.hisp.dhis.program.Program;
import org.hisp.dhis.program.ProgramDataElementDimensionItem;
import org.hisp.dhis.program.ProgramDataElementOptionDimensionItem;
import org.hisp.dhis.program.ProgramIndicator;
import org.hisp.dhis.program.ProgramTrackedEntityAttributeDimensionItem;
import org.hisp.dhis.program.ProgramTrackedEntityAttributeOptionDimensionItem;
import org.hisp.dhis.subexpression.SubexpressionDimensionItem;
import org.hisp.dhis.test.integration.PostgresIntegrationTestBase;
import org.hisp.dhis.trackedentity.TrackedEntityAttribute;
import org.hisp.dhis.visualization.Visualization;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@TestInstance(Lifecycle.PER_CLASS)
@Transactional
class DataDimensionItemStoreTest extends PostgresIntegrationTestBase {

  private static final List<String> COMPONENTS =
      List.of(
          "dataElementOperand",
          "reportingRate",
          "programDataElement",
          "programAttribute",
          "programDataElementOption",
          "programAttributeOption");

  private static final List<String> REFERENCES =
      List.of("indicator", "dataElement", "programIndicator", "expressionDimensionItem");

  @Autowired private IdentifiableObjectManager manager;

  @Autowired private DataDimensionItemStore store;

  @Autowired private CategoryService categoryService;

  @Autowired private PeriodService periodService;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Autowired private EntityManagerFactory entityManagerFactory;

  @Autowired
  @Qualifier("org.hisp.dhis.visualization.generic.VisualizationStore")
  private AnalyticalObjectStore<Visualization> visualizationStore;

  @Test
  @DisplayName("Get data dimension items with indicator refs")
  void getDataDimensionItemsWithIndicators() {
    // given 4 data dimension items exist
    IndicatorType indicatorType = createIndicatorType('t');
    manager.save(indicatorType);

    Indicator indicator1 = createIndicator('a', indicatorType);
    Indicator indicator2 = createIndicator('b', indicatorType);
    Indicator indicator3 = createIndicator('c', indicatorType);

    manager.save(indicator1);
    manager.save(indicator2);
    manager.save(indicator3);

    DataElement element = createDataElement('a');
    manager.save(element);

    // 3 of which have indicators
    DataDimensionItem item1 = DataDimensionItem.create(indicator1);
    DataDimensionItem item2 = DataDimensionItem.create(indicator2);
    DataDimensionItem item3 = DataDimensionItem.create(indicator3);

    // 1 of which has no indicator
    DataDimensionItem item4 = DataDimensionItem.create(element);

    store.save(item1);
    store.save(item2);
    store.save(item3);
    store.save(item4);

    // assert all 4 items exist before further checks
    List<DataDimensionItem> all = store.getAll();
    assertEquals(4, all.size());

    // when searching for data dimension items with specific indicator refs
    List<DataDimensionItem> matchedItems =
        store.getIndicatorDataDimensionItems(List.of(indicator1, indicator2));

    // then 2 data dimension items with matching indicators are retrieved
    assertEquals(2, matchedItems.size());
    assertTrue(matchedItems.contains(item1));
    assertTrue(matchedItems.contains(item2));

    // and the other 2 data dimension items with non-matching indicator refs are not retrieved
    assertFalse(matchedItems.contains(item3));
    assertFalse(matchedItems.contains(item4));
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

  /**
   * Every reference column gets a different row, so a join column mapped onto the wrong component
   * or property fails the comparison.
   */
  @Test
  @DisplayName("every mapped property is written to its column and read back")
  void testColumnsRoundTrip() {
    References r1 = createAndSaveReferences('R');
    References r2 = createAndSaveReferences('S');
    References r3 = createAndSaveReferences('T');
    References r4 = createAndSaveReferences('U');
    DataDimensionItem item = new DataDimensionItem();
    item.setIndicator(r1.indicator());
    item.setDataElement(r1.dataElement());
    item.setDataElementOperand(new DataElementOperand(r2.dataElement(), r1.optionCombo()));
    item.setReportingRate(new ReportingRate(r1.dataSet(), ReportingRateMetric.EXPECTED_REPORTS));
    item.setProgramIndicator(r1.programIndicator());
    item.setProgramDataElement(new ProgramDataElementDimensionItem(r1.program(), r3.dataElement()));
    item.setProgramAttribute(
        new ProgramTrackedEntityAttributeDimensionItem(r2.program(), r1.attribute()));
    item.setExpressionDimensionItem(r1.expression());
    item.setProgramDataElementOption(
        new ProgramDataElementOptionDimensionItem(r3.program(), r4.dataElement(), r1.option()));
    item.setProgramAttributeOption(
        new ProgramTrackedEntityAttributeOptionDimensionItem(
            r4.program(), r2.attribute(), r2.option()));
    store.save(item);
    entityManager.flush();

    Map<String, Object> expected = new HashMap<>();
    expected.put("indicatorid", r1.indicator().getId());
    expected.put("dataelementid", r1.dataElement().getId());
    expected.put("dataelementoperand_dataelementid", r2.dataElement().getId());
    expected.put("dataelementoperand_categoryoptioncomboid", r1.optionCombo().getId());
    expected.put("datasetid", r1.dataSet().getId());
    expected.put("metric", "EXPECTED_REPORTS");
    expected.put("programindicatorid", r1.programIndicator().getId());
    expected.put("programdataelement_programid", r1.program().getId());
    expected.put("programdataelement_dataelementid", r3.dataElement().getId());
    expected.put("programattribute_programid", r2.program().getId());
    expected.put("programattribute_attributeid", r1.attribute().getId());
    expected.put("expressiondimensionitemid", r1.expression().getId());
    expected.put("programdataelementoption_programid", r3.program().getId());
    expected.put("programdataelementoption_dataelementid", r4.dataElement().getId());
    expected.put("programdataelementoption_optionid", r1.option().getId());
    expected.put("programattributeoption_programid", r4.program().getId());
    expected.put("programattributeoption_attributeid", r2.attribute().getId());
    expected.put("programattributeoption_optionid", r2.option().getId());
    assertEquals(
        expected,
        jdbcTemplate.queryForMap(
            "select "
                + String.join(", ", expected.keySet())
                + " from datadimensionitem where datadimensionitemid = ?",
            item.getId()));

    clearSessionAndSecondLevelCache();

    DataDimensionItem reloaded = entityManager.find(DataDimensionItem.class, item.getId());
    assertEquals(r1.indicator().getUid(), reloaded.getIndicator().getUid());
    assertEquals(r1.dataElement().getUid(), reloaded.getDataElement().getUid());
    DataElementOperand operand = reloaded.getDataElementOperand();
    assertEquals(r2.dataElement().getUid(), operand.getDataElement().getUid());
    assertEquals(r1.optionCombo().getUid(), operand.getCategoryOptionCombo().getUid());
    assertEquals(r1.dataSet().getUid(), reloaded.getReportingRate().getDataSet().getUid());
    assertEquals(ReportingRateMetric.EXPECTED_REPORTS, reloaded.getReportingRate().getMetric());
    assertEquals(r1.programIndicator().getUid(), reloaded.getProgramIndicator().getUid());
    ProgramDataElementDimensionItem programDataElement = reloaded.getProgramDataElement();
    assertEquals(r1.program().getUid(), programDataElement.getProgram().getUid());
    assertEquals(r3.dataElement().getUid(), programDataElement.getDataElement().getUid());
    ProgramTrackedEntityAttributeDimensionItem programAttribute = reloaded.getProgramAttribute();
    assertEquals(r2.program().getUid(), programAttribute.getProgram().getUid());
    assertEquals(r1.attribute().getUid(), programAttribute.getAttribute().getUid());
    assertEquals(r1.expression().getUid(), reloaded.getExpressionDimensionItem().getUid());
    ProgramDataElementOptionDimensionItem dataElementOption =
        reloaded.getProgramDataElementOption();
    assertEquals(r3.program().getUid(), dataElementOption.getProgram().getUid());
    assertEquals(r4.dataElement().getUid(), dataElementOption.getDataElement().getUid());
    assertEquals(r1.option().getUid(), dataElementOption.getOption().getUid());
    ProgramTrackedEntityAttributeOptionDimensionItem attributeOption =
        reloaded.getProgramAttributeOption();
    assertEquals(r4.program().getUid(), attributeOption.getProgram().getUid());
    assertEquals(r2.attribute().getUid(), attributeOption.getAttribute().getUid());
    assertEquals(r2.option().getUid(), attributeOption.getOption().getUid());
  }

  @Test
  @DisplayName("components whose columns are all null load as null")
  void testComponentsWithNullColumnsLoadAsNull() {
    References refs = createAndSaveReferences('N');
    DataDimensionItem item = DataDimensionItem.create(refs.indicator());
    store.save(item);
    entityManager.flush();

    clearSessionAndSecondLevelCache();

    DataDimensionItem reloaded = entityManager.find(DataDimensionItem.class, item.getId());
    assertEquals(DataDimensionItemType.INDICATOR, reloaded.getDataDimensionItemType());
    assertNull(reloaded.getDataElementOperand());
    assertNull(reloaded.getReportingRate());
    assertNull(reloaded.getProgramDataElement());
    assertNull(reloaded.getProgramAttribute());
    assertNull(reloaded.getProgramDataElementOption());
    assertNull(reloaded.getProgramAttributeOption());
  }

  @Test
  @DisplayName(
      "a loaded item returns the same operand on every call and persists changes made to it")
  void testOperandChangesArePersisted() {
    References refs = createAndSaveReferences('O');
    DataElementOperand operand = new DataElementOperand(refs.dataElement());
    DataDimensionItem item = DataDimensionItem.create(operand);
    store.save(item);
    entityManager.flush();
    assertSame(operand, item.getDataElementOperand());

    clearSessionAndSecondLevelCache();

    DataDimensionItem reloaded = entityManager.find(DataDimensionItem.class, item.getId());
    assertEquals(DataDimensionItemType.DATA_ELEMENT_OPERAND, reloaded.getDataDimensionItemType());
    DataElementOperand loaded = reloaded.getDataElementOperand();
    assertSame(loaded, reloaded.getDataElementOperand());
    assertSame(loaded, reloaded.getDimensionalItemObject());
    assertNull(loaded.getCategoryOptionCombo());

    loaded.setCategoryOptionCombo(refs.optionCombo());
    entityManager.flush();

    assertEquals(
        refs.optionCombo().getId(),
        jdbcTemplate.queryForObject(
            "select dataelementoperand_categoryoptioncomboid from datadimensionitem"
                + " where datadimensionitemid = ?",
            Long.class,
            item.getId()));
  }

  @Test
  @DisplayName("the subexpression dimension item is kept in memory but not persisted")
  void testSubexpressionIsNotPersisted() {
    SubexpressionDimensionItem subexpression = new SubexpressionDimensionItem("1", List.of(), null);
    DataDimensionItem item = DataDimensionItem.create(subexpression);
    store.save(item);
    entityManager.flush();
    assertSame(subexpression, item.getSubexpressionDimensionItem());

    clearSessionAndSecondLevelCache();

    assertNull(
        entityManager.find(DataDimensionItem.class, item.getId()).getSubexpressionDimensionItem());
  }

  @Test
  @DisplayName("the references and the components are the mapped properties")
  void testMappedProperties() {
    assertEquals(
        Set.copyOf(concat(REFERENCES, COMPONENTS)), Set.of(persister().getPropertyNames()));
  }

  @Test
  @DisplayName("every property is nullable")
  void testNullability() {
    EntityPersister persister = persister();
    String[] names = persister.getPropertyNames();
    boolean[] nullable = persister.getPropertyNullability();

    for (int i = 0; i < names.length; i++) {
      assertTrue(nullable[i], names[i]);
    }
  }

  @Test
  @DisplayName("every reference, also inside the components, is a lazy many-to-one")
  void testReferencesAreLazy() {
    EntityPersister persister = persister();
    for (String property : REFERENCES) {
      ManyToOneType type =
          assertInstanceOf(ManyToOneType.class, persister.getPropertyType(property), property);
      assertFalse(type.isEager(null), property);
    }

    Map<String, List<String>> componentReferences = new HashMap<>();
    for (String component : COMPONENTS) {
      ComponentType type =
          assertInstanceOf(ComponentType.class, persister.getPropertyType(component), component);
      Type[] subtypes = type.getSubtypes();
      List<String> references = new ArrayList<>();
      for (int i = 0; i < subtypes.length; i++) {
        if (subtypes[i] instanceof ManyToOneType manyToOne) {
          assertFalse(manyToOne.isEager(null), component + "." + type.getPropertyNames()[i]);
          references.add(type.getPropertyNames()[i]);
        }
      }
      componentReferences.put(component, references.stream().sorted().toList());
    }
    assertEquals(
        Map.of(
            "dataElementOperand", List.of("categoryOptionCombo", "dataElement"),
            "reportingRate", List.of("dataSet"),
            "programDataElement", List.of("dataElement", "program"),
            "programAttribute", List.of("attribute", "program"),
            "programDataElementOption", List.of("dataElement", "option", "program"),
            "programAttributeOption", List.of("attribute", "option", "program")),
        componentReferences);
  }

  @Test
  @DisplayName("the entity is cached read-write")
  void testCacheStrategy() {
    assertEquals(AccessType.READ_WRITE, persister().getCacheAccessStrategy().getAccessType());
  }

  @Test
  @DisplayName("visualization queries find items through component paths")
  void testAnalyticalObjectQueriesThroughComponentPaths() {
    References refs = createAndSaveReferences('Q');
    DataElement otherElement = createDataElement('q');
    manager.save(otherElement);
    Visualization byOperand = createVisualization('a');
    byOperand.addDataDimensionItem(new DataElementOperand(refs.dataElement()));
    Visualization byProgramDataElement = createVisualization('b');
    byProgramDataElement.addDataDimensionItem(
        new ProgramDataElementDimensionItem(refs.program(), refs.dataElement()));
    Visualization byReportingRate = createVisualization('c');
    byReportingRate.addDataDimensionItem(new ReportingRate(refs.dataSet()));
    Visualization unrelated = createVisualization('d');
    unrelated.addDataDimensionItem(otherElement);
    visualizationStore.save(byOperand);
    visualizationStore.save(byProgramDataElement);
    visualizationStore.save(byReportingRate);
    visualizationStore.save(unrelated);
    clearSessionAndSecondLevelCache();

    assertEquals(
        Set.of(byOperand.getUid(), byProgramDataElement.getUid()),
        uids(visualizationStore.getAnalyticalObjects(refs.dataElement())));
    assertEquals(
        Set.of(byReportingRate.getUid()),
        uids(visualizationStore.getAnalyticalObjects(refs.dataSet())));
  }

  @Test
  @DisplayName("the data element HQL query and the operand option combo update work")
  void testStoreQueries() {
    References refs = createAndSaveReferences('S');
    DataDimensionItem byElement = DataDimensionItem.create(refs.dataElement());
    DataDimensionItem byOperand =
        DataDimensionItem.create(new DataElementOperand(refs.dataElement(), refs.optionCombo()));
    store.save(byElement);
    store.save(byOperand);
    entityManager.flush();
    assertNotEquals(
        categoryService.getDefaultCategoryOptionCombo().getId(), refs.optionCombo().getId());

    assertEquals(
        List.of(byElement.getId()),
        store.getDataElementDataDimensionItems(List.of(refs.dataElement())).stream()
            .map(DataDimensionItem::getId)
            .toList());

    CategoryOptionCombo defaultCombo = categoryService.getDefaultCategoryOptionCombo();
    assertEquals(
        1,
        store.updateDeoCategoryOptionCombo(
            List.of(refs.optionCombo().getId()), defaultCombo.getId()));
    clearSessionAndSecondLevelCache();
    assertEquals(
        defaultCombo.getUid(),
        entityManager
            .find(DataDimensionItem.class, byOperand.getId())
            .getDataElementOperand()
            .getCategoryOptionCombo()
            .getUid());
  }

  @Test
  @DisplayName("a visualization saves its items through its list and orphan-deletes removed ones")
  void testVisualizationOwnsItsItems() {
    References refs = createAndSaveReferences('V');
    Visualization visualization = createVisualization('v');
    visualization.addDataDimensionItem(refs.indicator());
    visualization.addDataDimensionItem(new ReportingRate(refs.dataSet()));
    visualizationStore.save(visualization);
    entityManager.flush();
    List<Integer> ids =
        visualization.getDataDimensionItems().stream().map(DataDimensionItem::getId).toList();
    assertEquals(2, countItems(ids));

    visualization.getDataDimensionItems().remove(1);
    entityManager.flush();
    clearSessionAndSecondLevelCache();

    assertEquals(1, countItems(ids));
    Visualization reloaded = visualizationStore.getByUid(visualization.getUid());
    assertEquals(
        List.of(DataDimensionItemType.INDICATOR),
        reloaded.getDataDimensionItems().stream()
            .map(DataDimensionItem::getDataDimensionItemType)
            .toList());
  }

  private record References(
      Indicator indicator,
      DataElement dataElement,
      CategoryOptionCombo optionCombo,
      DataSet dataSet,
      Program program,
      ProgramIndicator programIndicator,
      TrackedEntityAttribute attribute,
      Option option,
      ExpressionDimensionItem expression) {}

  private References createAndSaveReferences(char c) {
    IndicatorType indicatorType = createIndicatorType(c);
    manager.save(indicatorType);
    Indicator indicator = createIndicator(c, indicatorType);
    manager.save(indicator);
    DataElement dataElement = createDataElement(c);
    manager.save(dataElement);
    CategoryOption categoryOption = createCategoryOption(c);
    manager.save(categoryOption);
    Category category = createCategory(c, categoryOption);
    manager.save(category);
    CategoryCombo categoryCombo = createCategoryCombo(c, category);
    manager.save(categoryCombo);
    CategoryOptionCombo optionCombo = createCategoryOptionCombo(categoryCombo, categoryOption);
    manager.save(optionCombo);
    DataSet dataSet =
        createDataSet(c, periodService.reloadPeriodType(PeriodType.getPeriodTypeByName("Monthly")));
    manager.save(dataSet);
    Program program = createProgram(c);
    manager.save(program);
    ProgramIndicator programIndicator = createProgramIndicator(c, program, "1", null);
    manager.save(programIndicator);
    TrackedEntityAttribute attribute = createTrackedEntityAttribute(c);
    manager.save(attribute);
    Option option = createOption(c);
    OptionSet optionSet = createOptionSet(c, option);
    optionSet.setValueType(ValueType.TEXT);
    manager.save(optionSet);
    option.setOptionSet(optionSet);
    manager.save(option);
    ExpressionDimensionItem expression = new ExpressionDimensionItem("1", "Expression " + c);
    expression.setAutoFields();
    expression.setName("Expression" + c);
    expression.setShortName("Expression" + c);
    manager.save(expression);
    return new References(
        indicator,
        dataElement,
        optionCombo,
        dataSet,
        program,
        programIndicator,
        attribute,
        option,
        expression);
  }

  private int countItems(List<Integer> ids) {
    return jdbcTemplate.queryForObject(
        "select count(*) from datadimensionitem where datadimensionitemid = any (?)",
        Integer.class,
        (Object) ids.toArray(new Integer[0]));
  }

  private static Set<String> uids(List<Visualization> visualizations) {
    return visualizations.stream().map(Visualization::getUid).collect(Collectors.toSet());
  }

  private static List<String> concat(List<String> a, List<String> b) {
    return Stream.concat(a.stream(), b.stream()).toList();
  }

  private EntityPersister persister() {
    return entityManagerFactory
        .unwrap(SessionFactoryImplementor.class)
        .getMetamodel()
        .entityPersister(DataDimensionItem.class);
  }

  /** Reloads must hit the database, not the second-level cache. */
  private void clearSessionAndSecondLevelCache() {
    clearSession();
    entityManagerFactory.getCache().evictAll();
  }
}
