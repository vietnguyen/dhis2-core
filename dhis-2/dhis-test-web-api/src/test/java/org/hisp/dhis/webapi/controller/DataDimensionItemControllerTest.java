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

import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.hisp.dhis.common.DataDimensionItem;
import org.hisp.dhis.http.HttpStatus;
import org.hisp.dhis.jsontree.JsonObject;
import org.hisp.dhis.schema.Property;
import org.hisp.dhis.schema.SchemaService;
import org.hisp.dhis.test.webapi.PostgresControllerIntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

/** Tests how the data dimension items of a visualization are imported, served and updated. */
@Transactional
class DataDimensionItemControllerTest extends PostgresControllerIntegrationTestBase {

  private static final String VISUALIZATION_UID = "ddiVisual01";

  private static final String METADATA =
      """
      {
        "indicatorTypes": [{"id": "ddiIndTyp01", "name": "Ddi type", "factor": 1}],
        "indicators": [
          {"id": "ddiIndica01", "name": "Ddi indicator", "shortName": "Ddi indicator",
           "indicatorType": {"id": "ddiIndTyp01"}, "numerator": "1", "denominator": "1"}
        ],
        "options": [
          {"id": "ddiOption01", "name": "Ddi option", "code": "DDI_OPTION",
           "optionSet": {"id": "ddiOptSet01"}}
        ],
        "optionSets": [
          {"id": "ddiOptSet01", "name": "Ddi option set", "valueType": "TEXT",
           "options": [{"id": "ddiOption01"}]}
        ],
        "dataElements": [
          {"id": "ddiDataEl01", "name": "Ddi data element", "shortName": "Ddi data element",
           "valueType": "NUMBER", "domainType": "AGGREGATE", "aggregationType": "SUM"},
          {"id": "ddiDataEl02", "name": "Ddi event element", "shortName": "Ddi event element",
           "valueType": "TEXT", "domainType": "TRACKER", "aggregationType": "NONE",
           "optionSet": {"id": "ddiOptSet01"}}
        ],
        "dataSets": [
          {"id": "ddiDataSe01", "name": "Ddi data set", "shortName": "Ddi data set",
           "periodType": "Monthly", "dataSetElements": [{"dataElement": {"id": "ddiDataEl01"}}]}
        ],
        "trackedEntityAttributes": [
          {"id": "ddiAttrib01", "name": "Ddi attribute", "shortName": "Ddi attribute",
           "valueType": "TEXT", "aggregationType": "NONE", "optionSet": {"id": "ddiOptSet01"}}
        ],
        "trackedEntityTypes": [{"id": "ddiTeType01", "name": "Ddi type", "shortName": "Ddi type"}],
        "programs": [
          {"id": "ddiProgra01", "name": "Ddi program", "shortName": "Ddi program",
           "programType": "WITH_REGISTRATION", "trackedEntityType": {"id": "ddiTeType01"},
           "programStages": [{"id": "ddiStage001"}],
           "programTrackedEntityAttributes": [{"trackedEntityAttribute": {"id": "ddiAttrib01"}}]}
        ],
        "programStages": [
          {"id": "ddiStage001", "name": "Ddi stage", "program": {"id": "ddiProgra01"},
           "programStageDataElements": [{"dataElement": {"id": "ddiDataEl02"}}]}
        ],
        "programIndicators": [
          {"id": "ddiProgIn01", "name": "Ddi program indicator",
           "shortName": "Ddi program indicator", "program": {"id": "ddiProgra01"},
           "expression": "1", "analyticsType": "EVENT"}
        ],
        "expressionDimensionItems": [
          {"id": "ddiExpres01", "name": "Ddi expression", "shortName": "Ddi expression",
           "expression": "1"}
        ],
        "visualizations": [
          {"id": "ddiVisual01", "name": "Ddi visualization", "type": "PIVOT_TABLE",
           "dataDimensionItems": [
             {"dataDimensionItemType": "INDICATOR", "indicator": {"id": "ddiIndica01"}},
             {"dataDimensionItemType": "DATA_ELEMENT", "dataElement": {"id": "ddiDataEl01"}},
             {"dataDimensionItemType": "DATA_ELEMENT_OPERAND",
              "dataElementOperand": {"dataElement": {"id": "ddiDataEl01"},
                                     "categoryOptionCombo": {"id": "HllvX50cXC0"}}},
             {"dataDimensionItemType": "REPORTING_RATE",
              "reportingRate": {"dataSet": {"id": "ddiDataSe01"}, "metric": "ACTUAL_REPORTS"}},
             {"dataDimensionItemType": "PROGRAM_INDICATOR",
              "programIndicator": {"id": "ddiProgIn01"}},
             {"dataDimensionItemType": "PROGRAM_DATA_ELEMENT",
              "programDataElement": {"program": {"id": "ddiProgra01"},
                                     "dataElement": {"id": "ddiDataEl02"}}},
             {"dataDimensionItemType": "PROGRAM_ATTRIBUTE",
              "programAttribute": {"program": {"id": "ddiProgra01"},
                                   "attribute": {"id": "ddiAttrib01"}}},
             {"dataDimensionItemType": "EXPRESSION_DIMENSION_ITEM",
              "expressionDimensionItem": {"id": "ddiExpres01"}}
           ]}
        ]
      }
      """;

  private static final List<String> EXPECTED_ROWS =
      List.of(
          "indicator=ddiIndica01",
          "dataelement=ddiDataEl01",
          "operand_dataelement=ddiDataEl01,operand_optioncombo=HllvX50cXC0",
          "dataset=ddiDataSe01,metric=ACTUAL_REPORTS",
          "programindicator=ddiProgIn01",
          "programdataelement_program=ddiProgra01,programdataelement_dataelement=ddiDataEl02",
          "programattribute_program=ddiProgra01,programattribute_attribute=ddiAttrib01",
          "expressiondimensionitem=ddiExpres01");

  @Autowired private EntityManagerFactory entityManagerFactory;

  @Autowired private JdbcTemplate jdbcTemplate;

  @Autowired private SchemaService schemaService;

  @Test
  void testDynamicSchemaReportsThePersistedProperties() {
    Map<String, Boolean> persisted =
        schemaService.getSchema(DataDimensionItem.class).getProperties().stream()
            .collect(Collectors.toMap(Property::getName, Property::isPersisted));

    assertEquals(
        Map.ofEntries(
            Map.entry("dataDimensionItemType", false),
            Map.entry("indicator", true),
            Map.entry("dataElement", true),
            Map.entry("dataElementOperand", true),
            Map.entry("reportingRate", true),
            Map.entry("programIndicator", true),
            Map.entry("programDataElement", true),
            Map.entry("programAttribute", true),
            Map.entry("expressionDimensionItem", true),
            Map.entry("subexpressionDimensionItem", false),
            Map.entry("programDataElementOption", true),
            Map.entry("programAttributeOption", true)),
        persisted);
  }

  @Test
  void testImportWritesEveryItemColumnAndReimportKeepsThem() {
    importMetadata();

    assertEquals(EXPECTED_ROWS, itemRows());

    assertEquals(
        "OK", POST("/metadata", METADATA).content(HttpStatus.OK).getString("status").string());

    assertEquals(EXPECTED_ROWS, itemRows());
  }

  @Test
  void testGetServesEveryItemWithItsTypeAndReferences() {
    importMetadata();

    List<JsonObject> items = getItems();

    assertEquals(
        List.of(
            "INDICATOR",
            "DATA_ELEMENT",
            "DATA_ELEMENT_OPERAND",
            "REPORTING_RATE",
            "PROGRAM_INDICATOR",
            "PROGRAM_DATA_ELEMENT",
            "PROGRAM_ATTRIBUTE",
            "EXPRESSION_DIMENSION_ITEM"),
        items.stream().map(i -> i.getString("dataDimensionItemType").string()).toList());
    assertEquals(Set.of("dataDimensionItemType", "indicator"), Set.copyOf(items.get(0).names()));
    assertEquals("ddiIndica01", items.get(0).getString("indicator.id").string());
    assertEquals("ddiDataEl01", items.get(1).getString("dataElement.id").string());
    assertEquals(
        "ddiDataEl01.HllvX50cXC0",
        items.get(2).getString("dataElementOperand.dimensionItem").string());
    assertEquals(
        "ddiDataSe01.ACTUAL_REPORTS",
        items.get(3).getString("reportingRate.dimensionItem").string());
    assertEquals("ddiProgIn01", items.get(4).getString("programIndicator.id").string());
    assertEquals(
        "ddiProgra01.ddiDataEl02",
        items.get(5).getString("programDataElement.dimensionItem").string());
    assertEquals(
        "ddiProgra01.ddiAttrib01",
        items.get(6).getString("programAttribute.dimensionItem").string());
    assertEquals("ddiExpres01", items.get(7).getString("expressionDimensionItem.id").string());
  }

  @Test
  void testPutOfTheVisualizationRebuildsTheItemsFromItsDataDimension() {
    importMetadata();
    JsonObject visualization =
        GET("/visualizations/{uid}?fields=id,name,type", VISUALIZATION_UID).content(HttpStatus.OK);
    String body =
        """
        {"id": "%s", "name": "%s", "type": "%s",
         "columns": [{"dimension": "dx", "items": [
           {"id": "ddiIndica01"}, {"id": "ddiDataEl01.HllvX50cXC0"},
           {"id": "ddiDataSe01.EXPECTED_REPORTS"}, {"id": "ddiProgra01.ddiDataEl02"},
           {"id": "ddiProgra01.ddiAttrib01"}, {"id": "ddiExpres01"}]}]}
        """
            .formatted(
                VISUALIZATION_UID,
                visualization.getString("name").string(),
                visualization.getString("type").string());

    assertStatus(HttpStatus.OK, PUT("/visualizations/" + VISUALIZATION_UID, body));

    assertEquals(
        List.of(
            "indicator=ddiIndica01",
            "operand_dataelement=ddiDataEl01,operand_optioncombo=HllvX50cXC0",
            "dataset=ddiDataSe01,metric=EXPECTED_REPORTS",
            "programdataelement_program=ddiProgra01,programdataelement_dataelement=ddiDataEl02",
            "programattribute_program=ddiProgra01,programattribute_attribute=ddiAttrib01",
            "expressiondimensionitem=ddiExpres01"),
        itemRows());
  }

  /**
   * Only items whose references are plain identifiable objects: JSON PATCH serializes the
   * visualization with plain Jackson, which writes the operand, reporting rate and program items as
   * nameable objects without their references, so they do not survive a patch.
   */
  @Test
  void testJsonPatchOfTheVisualizationKeepsTheItems() {
    importMetadata();
    String visualization =
        """
        {"visualizations": [{"id": "ddiVisual02", "name": "Ddi patched", "type": "PIVOT_TABLE",
          "dataDimensionItems": [
            {"dataDimensionItemType": "INDICATOR", "indicator": {"id": "ddiIndica01"}},
            {"dataDimensionItemType": "DATA_ELEMENT", "dataElement": {"id": "ddiDataEl01"}},
            {"dataDimensionItemType": "PROGRAM_INDICATOR",
             "programIndicator": {"id": "ddiProgIn01"}},
            {"dataDimensionItemType": "EXPRESSION_DIMENSION_ITEM",
             "expressionDimensionItem": {"id": "ddiExpres01"}}]}]}
        """;
    importMetadata(visualization);
    List<String> expected =
        List.of(
            "indicator=ddiIndica01",
            "dataelement=ddiDataEl01",
            "programindicator=ddiProgIn01",
            "expressiondimensionitem=ddiExpres01");
    assertEquals(expected, itemRows("ddiVisual02"));

    assertStatus(
        HttpStatus.OK,
        PATCH(
            "/visualizations/ddiVisual02",
            "[{'op':'replace','path':'/description','value':'patched'}]"));

    assertEquals(expected, itemRows("ddiVisual02"));
  }

  private void importMetadata() {
    importMetadata(METADATA);
  }

  private void importMetadata(String metadata) {
    assertEquals(
        "OK",
        POST("/metadata", metadata).content(HttpStatus.OK).getString("status").string(),
        "metadata import");
    startNewSessionWithEmptyCache();
  }

  private List<JsonObject> getItems() {
    startNewSessionWithEmptyCache();
    return GET("/visualizations/{uid}?fields=dataDimensionItems", VISUALIZATION_UID)
        .content(HttpStatus.OK)
        .getArray("dataDimensionItems")
        .asList(JsonObject.class)
        .stream()
        .toList();
  }

  /** Later reads must hit the database, not the session or second-level cache. */
  private void startNewSessionWithEmptyCache() {
    startNewRequestSession();
    entityManagerFactory.getCache().evictAll();
  }

  /** The item rows of the visualization in list order, as non-null {@code column=uid} pairs. */
  private List<String> itemRows() {
    return itemRows(VISUALIZATION_UID);
  }

  private List<String> itemRows(String visualizationUid) {
    startNewRequestSession();
    return jdbcTemplate.queryForList(
        "select concat_ws(',', 'indicator=' || i.uid, 'dataelement=' || de.uid,"
            + " 'operand_dataelement=' || ode.uid, 'operand_optioncombo=' || coc.uid,"
            + " 'dataset=' || ds.uid, 'metric=' || d.metric,"
            + " 'programindicator=' || pi.uid,"
            + " 'programdataelement_program=' || pdep.uid,"
            + " 'programdataelement_dataelement=' || pdede.uid,"
            + " 'programattribute_program=' || pap.uid,"
            + " 'programattribute_attribute=' || paa.uid,"
            + " 'expressiondimensionitem=' || edi.uid,"
            + " 'programdataelementoption_program=' || pdeop.uid,"
            + " 'programdataelementoption_dataelement=' || pdeode.uid,"
            + " 'programdataelementoption_option=' || pdeoo.uid,"
            + " 'programattributeoption_program=' || paop.uid,"
            + " 'programattributeoption_attribute=' || paoa.uid,"
            + " 'programattributeoption_option=' || paoo.uid)"
            + " from visualization v"
            + " join visualization_datadimensionitems vd on vd.visualizationid = v.visualizationid"
            + " join datadimensionitem d on d.datadimensionitemid = vd.datadimensionitemid"
            + " left join indicator i on i.indicatorid = d.indicatorid"
            + " left join dataelement de on de.dataelementid = d.dataelementid"
            + " left join dataelement ode on ode.dataelementid = d.dataelementoperand_dataelementid"
            + " left join categoryoptioncombo coc"
            + " on coc.categoryoptioncomboid = d.dataelementoperand_categoryoptioncomboid"
            + " left join dataset ds on ds.datasetid = d.datasetid"
            + " left join programindicator pi on pi.programindicatorid = d.programindicatorid"
            + " left join program pdep on pdep.programid = d.programdataelement_programid"
            + " left join dataelement pdede"
            + " on pdede.dataelementid = d.programdataelement_dataelementid"
            + " left join program pap on pap.programid = d.programattribute_programid"
            + " left join trackedentityattribute paa"
            + " on paa.trackedentityattributeid = d.programattribute_attributeid"
            + " left join expressiondimensionitem edi"
            + " on edi.expressiondimensionitemid = d.expressiondimensionitemid"
            + " left join program pdeop on pdeop.programid = d.programdataelementoption_programid"
            + " left join dataelement pdeode"
            + " on pdeode.dataelementid = d.programdataelementoption_dataelementid"
            + " left join optionvalue pdeoo"
            + " on pdeoo.optionvalueid = d.programdataelementoption_optionid"
            + " left join program paop on paop.programid = d.programattributeoption_programid"
            + " left join trackedentityattribute paoa"
            + " on paoa.trackedentityattributeid = d.programattributeoption_attributeid"
            + " left join optionvalue paoo on paoo.optionvalueid = d.programattributeoption_optionid"
            + " where v.uid = ? order by vd.sort_order",
        String.class,
        visualizationUid);
  }
}
