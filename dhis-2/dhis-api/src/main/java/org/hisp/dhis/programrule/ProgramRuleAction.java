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

import static org.hisp.dhis.hibernate.HibernateProxyUtils.getRealClass;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlRootElement;
import com.google.common.base.MoreObjects;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Temporal;
import jakarta.persistence.TemporalType;
import jakarta.persistence.Transient;
import java.util.Date;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import org.hibernate.annotations.Cache;
import org.hibernate.annotations.CacheConcurrencyStrategy;
import org.hibernate.annotations.Type;
import org.hisp.dhis.attribute.AttributeValues;
import org.hisp.dhis.attribute.AttributeValuesDeserializer;
import org.hisp.dhis.attribute.AttributeValuesSerializer;
import org.hisp.dhis.audit.AuditAttribute;
import org.hisp.dhis.common.BaseIdentifiableObject;
import org.hisp.dhis.common.DxfNamespaces;
import org.hisp.dhis.common.IdScheme;
import org.hisp.dhis.common.IdentifiableObject;
import org.hisp.dhis.common.IdentifiableProperty;
import org.hisp.dhis.common.MetadataObject;
import org.hisp.dhis.common.OpenApi;
import org.hisp.dhis.common.Sortable;
import org.hisp.dhis.common.TranslationProperty;
import org.hisp.dhis.common.annotation.Description;
import org.hisp.dhis.dataelement.DataElement;
import org.hisp.dhis.legend.LegendSet;
import org.hisp.dhis.option.Option;
import org.hisp.dhis.option.OptionGroup;
import org.hisp.dhis.program.ProgramIndicator;
import org.hisp.dhis.program.ProgramStage;
import org.hisp.dhis.program.ProgramStageSection;
import org.hisp.dhis.program.notification.ProgramNotificationTemplate;
import org.hisp.dhis.schema.PropertyType;
import org.hisp.dhis.schema.annotation.Gist;
import org.hisp.dhis.schema.annotation.Gist.Include;
import org.hisp.dhis.schema.annotation.Property;
import org.hisp.dhis.schema.annotation.Property.Value;
import org.hisp.dhis.schema.annotation.PropertyRange;
import org.hisp.dhis.schema.annotation.PropertyTransformer;
import org.hisp.dhis.schema.transformer.UserPropertyTransformer;
import org.hisp.dhis.security.acl.Access;
import org.hisp.dhis.trackedentity.TrackedEntityAttribute;
import org.hisp.dhis.translation.Translatable;
import org.hisp.dhis.translation.Translation;
import org.hisp.dhis.user.User;
import org.hisp.dhis.user.sharing.Sharing;

/**
 * An action of a program rule, performed when the rule's condition is true.
 *
 * <p>The programruleaction table has no name, userid, sharing or attributevalues column, so this
 * entity implements {@link IdentifiableObject} directly instead of extending {@code
 * BaseMetadataObject} (which maps {@code createdBy} to userid). The name is kept in memory only, as
 * before, because equality of not yet saved actions depends on it. The other unsupported properties
 * are no-op stubs at the end of the class.
 *
 * @author Markus Bekken
 */
@Entity
@Table(name = "programruleaction")
@Cache(usage = CacheConcurrencyStrategy.READ_WRITE)
@JacksonXmlRootElement(localName = "programRuleAction", namespace = DxfNamespaces.DXF_2_0)
public class ProgramRuleAction implements IdentifiableObject, MetadataObject {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE)
  @Column(name = "programruleactionid")
  private long id;

  @AuditAttribute
  @Column(name = "uid", unique = true, nullable = false, length = 11)
  private String uid;

  @AuditAttribute
  @Column(name = "code", unique = true, length = 50)
  private String code;

  @Column(name = "created", nullable = false, updatable = false)
  @Temporal(TemporalType.TIMESTAMP)
  private Date created;

  @Column(name = "lastupdated", nullable = false)
  @Temporal(TemporalType.TIMESTAMP)
  private Date lastUpdated;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "lastupdatedby", foreignKey = @ForeignKey(name = "fk_lastupdateby_userid"))
  private User lastUpdatedBy;

  /** The name is not persisted: the programruleaction table has no name column. */
  @Transient private String name;

  @Embedded private TranslationProperty translations = new TranslationProperty();

  /** Link to this object in the API, set when it is rendered by the web layer. */
  @Transient private transient String href;

  /** Access information for this object. Applies to current user. */
  @Transient private transient Access access;

  /** The programRule that the action belongs to */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "programruleid",
      foreignKey = @ForeignKey(name = "fk_programruleaction_programrule"))
  private ProgramRule programRule;

  /**
   * The type of action that is performed when the action is effectuated
   *
   * <p>The actual action the ruleaction row is performing. Allowed values are:
   *
   * <ul>
   *   <li>{@code displaytext} Shows a text in the rulebound widget with the matching location
   *       string. location: the location code of the widget to display data in content: A hardcoded
   *       string to display data: a variable to be evaluated and displayed at the end of the
   *       string, can be null.
   *   <li>{@code displaykeyvaluepair} Shows a key data box with a hardcoded name and a variable
   *       value. location: the location code of the widget to display data in content: A hardcoded
   *       string to display as title in the key data box data: The variable to be evaluated and
   *       display in the lower half of the key data box.
   *   <li>{@code hidefield} Hides a dataelement from the page, as long as the dataelement is not
   *       containing a value. dataelement: the dataelement to hide.
   *   <li>{@code assignvariable} Assigns/calculates a value that can be further used by other
   *       rules. Make sure the priorities is set so the rules that depend on the calculation is run
   *       after the assignvariable-rule. content: the variable name to be assigned. “$severeanemia”
   *       for example. data: the expression to be evaluated and assigned to the content field. Can
   *       contain a hardcoded value(f.ex. “true”) or an expression that is evaluated(for exampple
   *       “$hemoglobin < 7”).
   *   <li>{@code showwarning} Shows a validation warning connected to a designated dataelement
   *       dataelement: the dataelement to show validationerror for content: the validation error
   *       itself
   *   <li>{@code showerror} Shows a validation error connected to a designated dataelement
   *       dataelement: the dataelement to show validationerror for content: the validation error
   *       itself
   * </ul>
   */
  @Enumerated(EnumType.STRING)
  @Column(name = "actiontype", nullable = false)
  private ProgramRuleActionType programRuleActionType;

  /**
   * The data element that is affected by the rule action. Used for:
   *
   * <p>
   *
   * <ul>
   *   <li>hidefield
   *   <li>showwarning
   *   <li>showerror
   * </ul>
   */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "dataelementid",
      foreignKey = @ForeignKey(name = "fk_programruleaction_dataelement"))
  private DataElement dataElement;

  /**
   * The data element that is affected by the rule action. Used for:
   *
   * <p>
   *
   * <ul>
   *   <li>hidefield
   *   <li>showwarning
   *   <li>showerror
   * </ul>
   */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "trackedentityattributeid",
      foreignKey = @ForeignKey(name = "fk_programruleaction_trackedentityattribute"))
  private TrackedEntityAttribute attribute;

  /**
   * The program indicator that is affected by the rule action. Used for:
   *
   * <ul>
   *   <li>hidefield
   * </ul>
   */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "programindicatorid",
      foreignKey = @ForeignKey(name = "fk_programruleaction_programindicator"))
  private ProgramIndicator programIndicator;

  /** The program stage section that is affected by the rule action. */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "programstagesectionid",
      foreignKey = @ForeignKey(name = "fk_programruleaction_programstagesection"))
  private ProgramStageSection programStageSection;

  /** The program stage that is affected by the rule action. */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "programstageid",
      foreignKey = @ForeignKey(name = "fk_programruleaction_programstage"))
  private ProgramStage programStage;

  /**
   * The program notification that will be triggered by the rule action. Used for:
   *
   * <ul>
   *   <li>sendmessage
   * </ul>
   */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "notificationtemplateid",
      foreignKey = @ForeignKey(name = "fk_programruleaction_notificationtemplate"))
  private ProgramNotificationTemplate notificationTemplate;

  /**
   * Used to determine which widget to display data for the two action types:
   *
   * <p>
   *
   * <ul>
   *   <li>displaytext
   *   <li>displaykeydata
   * </ul>
   */
  @Column(name = "location")
  private String location;

  /** Used by all the different actions. See “actions” */
  @Type(type = "text")
  @Column(name = "content", columnDefinition = "text")
  private String content;

  /**
   * Used by all the different actions. See “actions”. The data field will be evaluated, so it can
   * contain a rich expression.
   */
  @Type(type = "text")
  @Column(name = "data", columnDefinition = "text")
  private String data;

  /** Option affected by the rule action */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "optionid", foreignKey = @ForeignKey(name = "fk_programruleaction_option"))
  private Option option;

  /** Option group affected by the rule action */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "optiongroupid",
      foreignKey = @ForeignKey(name = "fk_programruleaction_optiongroup"))
  private OptionGroup optionGroup;

  /**
   * The time when the rule is going to be evaluated. This field is used to run only the rules that
   * makes sense at each stage of the rule validation. Default to {@link
   * ProgramRuleActionEvaluationTime#ALWAYS}
   */
  @Enumerated(EnumType.STRING)
  @Column(name = "evaluationtime", nullable = false)
  private ProgramRuleActionEvaluationTime programRuleActionEvaluationTime =
      ProgramRuleActionEvaluationTime.ALWAYS;

  /**
   * The environments where the rule is going to be evaluated. This field is used to run only the
   * rules that makes sense in each environment. Default to {@link
   * ProgramRuleActionEvaluationEnvironment#getDefault()}
   */
  @Type(type = "jsbProgramRuleEvaluationEnvironments")
  @Column(name = "environments")
  private Set<ProgramRuleActionEvaluationEnvironment> programRuleActionEvaluationEnvironments =
      ProgramRuleActionEvaluationEnvironment.getDefault();

  /**
   * The priority of the program rule action within the rule. The lower the priority, the earlier
   * the action is run. Null means that the action is run last (together with all other actions with
   * a null priority)
   */
  @Column(name = "priority")
  private Integer priority;

  /**
   * The legend set applied to this program rule action (only applies to key-value pair actions).
   */
  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(
      name = "legendsetid",
      foreignKey = @ForeignKey(name = "fk_programruleaction_legendsetid"))
  private LegendSet legendSet;

  // -------------------------------------------------------------------------
  // Constructors
  // -------------------------------------------------------------------------

  public ProgramRuleAction() {}

  public ProgramRuleAction(
      String name,
      ProgramRule programRule,
      ProgramRuleActionType programRuleActionType,
      DataElement dataElement,
      TrackedEntityAttribute attribute,
      ProgramStageSection programStageSection,
      ProgramStage programStage,
      ProgramIndicator programIndicator,
      String location,
      String content,
      String data,
      Option option,
      OptionGroup optionGroup) {
    this.name = name;
    this.programRule = programRule;
    this.programRuleActionType = programRuleActionType;
    this.dataElement = dataElement;
    this.attribute = attribute;
    this.programStageSection = programStageSection;
    this.programStage = programStage;
    this.programIndicator = programIndicator;
    this.location = location;
    this.content = content;
    this.data = data;
    this.option = option;
    this.optionGroup = optionGroup;
  }

  public ProgramRuleAction(
      String name,
      ProgramRule programRule,
      ProgramRuleActionType programRuleActionType,
      DataElement dataElement,
      TrackedEntityAttribute attribute,
      ProgramStageSection programStageSection,
      ProgramStage programStage,
      ProgramIndicator programIndicator,
      String location,
      String content,
      String data,
      Option option,
      OptionGroup optionGroup,
      ProgramRuleActionEvaluationTime evaluationTime,
      Set<ProgramRuleActionEvaluationEnvironment> environments) {
    this(
        name,
        programRule,
        programRuleActionType,
        dataElement,
        attribute,
        programStageSection,
        programStage,
        programIndicator,
        location,
        content,
        data,
        option,
        optionGroup);
    this.programRuleActionEvaluationTime = evaluationTime;
    this.programRuleActionEvaluationEnvironments = environments;
  }

  // -------------------------------------------------------------------------
  // Logic
  // -------------------------------------------------------------------------

  public boolean hasDataElement() {
    return this.dataElement != null;
  }

  public boolean hasTrackedEntityAttribute() {
    return this.attribute != null;
  }

  public boolean hasContent() {
    return this.content != null && !this.content.isEmpty();
  }

  public boolean hasNotification() {
    return getTemplateUid() != null;
  }

  public boolean hasOption() {
    return this.option != null;
  }

  public boolean hasOptionGroup() {
    return this.optionGroup != null;
  }

  public boolean hasProgramStage() {
    return programStage != null;
  }

  public boolean hasProgramStageSection() {
    return programStageSection != null;
  }

  // -------------------------------------------------------------------------
  // Getters and setters
  // -------------------------------------------------------------------------

  @JsonProperty
  @JsonSerialize(as = BaseIdentifiableObject.class)
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public ProgramRule getProgramRule() {
    return programRule;
  }

  public void setProgramRule(ProgramRule programRule) {
    this.programRule = programRule;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public ProgramRuleActionType getProgramRuleActionType() {
    return programRuleActionType;
  }

  public void setProgramRuleActionType(ProgramRuleActionType programRuleActionType) {
    this.programRuleActionType = programRuleActionType;
  }

  @JsonProperty
  @JsonSerialize(as = IdentifiableObject.class)
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public DataElement getDataElement() {
    return dataElement;
  }

  public void setDataElement(DataElement dataElement) {
    this.dataElement = dataElement;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  @Property(required = Property.Value.FALSE, owner = Property.Value.TRUE)
  public String getTemplateUid() {
    return notificationTemplate != null ? notificationTemplate.getUid() : null;
  }

  public void setTemplateUid(String templateUid) {
    if (templateUid == null) {
      notificationTemplate = null;
      return;
    }

    ProgramNotificationTemplate template = new ProgramNotificationTemplate();
    template.setUid(templateUid);
    setNotificationTemplate(template);
  }

  public ProgramNotificationTemplate getNotificationTemplate() {
    return notificationTemplate;
  }

  public void setNotificationTemplate(ProgramNotificationTemplate notificationTemplate) {
    this.notificationTemplate = notificationTemplate;
  }

  @JsonProperty("trackedEntityAttribute")
  @JsonSerialize(as = BaseIdentifiableObject.class)
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public TrackedEntityAttribute getAttribute() {
    return attribute;
  }

  public void setAttribute(TrackedEntityAttribute attribute) {
    this.attribute = attribute;
  }

  @JsonProperty
  @JsonSerialize(as = BaseIdentifiableObject.class)
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public ProgramIndicator getProgramIndicator() {
    return programIndicator;
  }

  public void setProgramIndicator(ProgramIndicator programIndicator) {
    this.programIndicator = programIndicator;
  }

  public void setProgramStage(ProgramStage programStage) {
    this.programStage = programStage;
  }

  @JsonProperty
  @JsonSerialize(as = BaseIdentifiableObject.class)
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public ProgramStage getProgramStage() {
    return programStage;
  }

  @JsonProperty
  @JsonSerialize(as = BaseIdentifiableObject.class)
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public ProgramStageSection getProgramStageSection() {
    return programStageSection;
  }

  public void setProgramStageSection(ProgramStageSection programStageSection) {
    this.programStageSection = programStageSection;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public String getLocation() {
    return location;
  }

  public void setLocation(String location) {
    this.location = location;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public String getContent() {
    return content;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  @Translatable(propertyName = "content", key = "CONTENT")
  public String getDisplayContent() {
    return translationProperty().getTranslation("CONTENT", getContent());
  }

  public void setContent(String content) {
    this.content = content;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public String getData() {
    return data;
  }

  public void setData(String data) {
    this.data = data;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public Option getOption() {
    return option;
  }

  public void setOption(Option option) {
    this.option = option;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public OptionGroup getOptionGroup() {
    return optionGroup;
  }

  public void setOptionGroup(OptionGroup optionGroup) {
    this.optionGroup = optionGroup;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public Integer getPriority() {
    return priority;
  }

  public void setPriority(Integer priority) {
    this.priority = priority;
  }

  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public LegendSet getLegendSet() {
    return legendSet;
  }

  public void setLegendSet(LegendSet legendSet) {
    this.legendSet = legendSet;
  }

  @JsonProperty
  @JacksonXmlProperty(localName = "evaluationTime", namespace = DxfNamespaces.DXF_2_0)
  public ProgramRuleActionEvaluationTime getProgramRuleActionEvaluationTime() {
    return programRuleActionEvaluationTime;
  }

  public void setProgramRuleActionEvaluationTime(
      ProgramRuleActionEvaluationTime programRuleActionEvaluationTime) {
    this.programRuleActionEvaluationTime = programRuleActionEvaluationTime;
  }

  @JsonProperty
  @JacksonXmlElementWrapper(localName = "evaluationEnvironments", namespace = DxfNamespaces.DXF_2_0)
  @JacksonXmlProperty(localName = "evaluationEnvironment", namespace = DxfNamespaces.DXF_2_0)
  public Set<ProgramRuleActionEvaluationEnvironment> getProgramRuleActionEvaluationEnvironments() {
    return programRuleActionEvaluationEnvironments;
  }

  public void setProgramRuleActionEvaluationEnvironments(
      Set<ProgramRuleActionEvaluationEnvironment> programRuleActionEvaluationEnvironments) {
    this.programRuleActionEvaluationEnvironments = programRuleActionEvaluationEnvironments;
  }

  // -------------------------------------------------------------------------
  // IdentifiableObject implementation
  // -------------------------------------------------------------------------

  @Override
  @JsonIgnore
  public long getId() {
    return id;
  }

  @Override
  public void setId(long id) {
    this.id = id;
  }

  @Override
  @JsonProperty(value = "id")
  @JacksonXmlProperty(localName = "id", isAttribute = true)
  @Description("The Unique Identifier for this Object.")
  @Property(value = PropertyType.IDENTIFIER, required = Value.FALSE)
  @PropertyRange(min = 11, max = 11)
  public String getUid() {
    return uid;
  }

  @Override
  public void setUid(String uid) {
    this.uid = uid;
  }

  @Override
  @JsonProperty
  @JacksonXmlProperty(isAttribute = true)
  @Description("The unique code for this Object.")
  @Property(PropertyType.IDENTIFIER)
  public String getCode() {
    return code;
  }

  @Override
  public void setCode(String code) {
    this.code = code;
  }

  @Override
  @JsonProperty
  @JacksonXmlProperty(isAttribute = true)
  @Description("The name of this Object. Required and unique.")
  @PropertyRange(min = 1)
  public String getName() {
    return name;
  }

  @Override
  public void setName(String name) {
    this.name = name;
  }

  @Override
  @Sortable(whenPersisted = false)
  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  @Translatable(propertyName = "name", key = "NAME")
  public String getDisplayName() {
    return translationProperty().getTranslation("NAME", getName());
  }

  @Override
  @JsonProperty
  @JacksonXmlProperty(isAttribute = true)
  @Description("The date this object was created.")
  @Property(value = PropertyType.DATE, required = Value.FALSE)
  public Date getCreated() {
    return created;
  }

  @Override
  public void setCreated(Date created) {
    this.created = created;
  }

  @Override
  @JsonProperty
  @JacksonXmlProperty(isAttribute = true)
  @Description("The date this object was last updated.")
  @Property(value = PropertyType.DATE, required = Value.FALSE)
  public Date getLastUpdated() {
    return lastUpdated;
  }

  @Override
  public void setLastUpdated(Date lastUpdated) {
    this.lastUpdated = lastUpdated;
  }

  @Override
  @OpenApi.Property(UserPropertyTransformer.UserDto.class)
  @JsonProperty
  @JsonSerialize(using = UserPropertyTransformer.JacksonSerialize.class)
  @JsonDeserialize(using = UserPropertyTransformer.JacksonDeserialize.class)
  @PropertyTransformer(UserPropertyTransformer.class)
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public User getLastUpdatedBy() {
    return lastUpdatedBy;
  }

  @Override
  public void setLastUpdatedBy(User lastUpdatedBy) {
    this.lastUpdatedBy = lastUpdatedBy;
  }

  @Override
  @Gist(included = Include.FALSE)
  @Sortable(value = false)
  @JsonProperty
  @JacksonXmlElementWrapper(localName = "translations", namespace = DxfNamespaces.DXF_2_0)
  @JacksonXmlProperty(localName = "translation", namespace = DxfNamespaces.DXF_2_0)
  public Set<Translation> getTranslations() {
    return translationProperty().getTranslations();
  }

  /** Clears out the translation cache. A null set is stored as an empty set. */
  @Override
  public void setTranslations(Set<Translation> translations) {
    translationProperty().setTranslations(translations != null ? translations : new HashSet<>());
  }

  /**
   * Returns the embedded translations, which Hibernate loads as null when the translations column
   * is null.
   */
  private TranslationProperty translationProperty() {
    if (translations == null) {
      translations = new TranslationProperty();
    }
    return translations;
  }

  @Override
  @Sortable(value = false)
  @JsonProperty(access = JsonProperty.Access.READ_ONLY)
  @JacksonXmlProperty(isAttribute = true)
  @Property(PropertyType.URL)
  public String getHref() {
    return href;
  }

  @Override
  public void setHref(String href) {
    this.href = href;
  }

  @Override
  @Sortable(value = false)
  @Gist(included = Include.FALSE)
  @JsonProperty(access = JsonProperty.Access.READ_ONLY)
  @JacksonXmlProperty(localName = "access", namespace = DxfNamespaces.DXF_2_0)
  public Access getAccess() {
    return access;
  }

  @Override
  public void setAccess(Access access) {
    this.access = access;
  }

  @Override
  public String getPropertyValue(IdScheme idScheme) {
    if (idScheme.isNull() || idScheme.is(IdentifiableProperty.UID)) {
      return uid;
    } else if (idScheme.is(IdentifiableProperty.CODE)) {
      return code;
    } else if (idScheme.is(IdentifiableProperty.NAME)) {
      return name;
    } else if (idScheme.is(IdentifiableProperty.ID)) {
      return id > 0 ? String.valueOf(id) : null;
    }
    return null;
  }

  @Override
  public String getDisplayPropertyValue(IdScheme idScheme) {
    if (idScheme.is(IdentifiableProperty.NAME)) {
      return getDisplayName();
    }
    return getPropertyValue(idScheme);
  }

  // -------------------------------------------------------------------------
  // hashCode, equals and toString
  // -------------------------------------------------------------------------

  @Override
  public int hashCode() {
    int result = getUid() != null ? getUid().hashCode() : 0;
    result = 31 * result + (getCode() != null ? getCode().hashCode() : 0);
    result = 31 * result + (getName() != null ? getName().hashCode() : 0);

    return result;
  }

  /** Class check uses the real class and get-methods to handle proxied objects. */
  @Override
  public boolean equals(Object obj) {
    return this == obj
        || obj instanceof IdentifiableObject other
            && getRealClass(this) == getRealClass(obj)
            && Objects.equals(getUid(), other.getUid())
            && Objects.equals(getCode(), other.getCode())
            && Objects.equals(getName(), other.getName());
  }

  @Override
  public String toString() {
    return MoreObjects.toStringHelper(getRealClass(this))
        .add("id", getId())
        .add("uid", getUid())
        .add("code", getCode())
        .add("name", getName())
        .add("created", getCreated())
        .add("lastUpdated", getLastUpdated())
        .toString();
  }

  // -------------------------------------------------------------------------
  // Unsupported IdentifiableObject methods
  // -------------------------------------------------------------------------

  /**
   * ProgramRuleAction does not support created by, the programruleaction table has no userid
   * column.
   */
  @Override
  @Deprecated(since = "2.44")
  @Gist(included = Include.FALSE)
  @OpenApi.Property(UserPropertyTransformer.UserDto.class)
  @JsonProperty
  @JsonSerialize(using = UserPropertyTransformer.JacksonSerialize.class)
  @JsonDeserialize(using = UserPropertyTransformer.JacksonDeserialize.class)
  @PropertyTransformer(UserPropertyTransformer.class)
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public User getCreatedBy() {
    return null;
  }

  /**
   * ProgramRuleAction does not support created by, the programruleaction table has no userid
   * column.
   */
  @Override
  @Deprecated(since = "2.44")
  public void setCreatedBy(User createdBy) {
    // Not supported
  }

  /**
   * ProgramRuleAction does not support created by, the programruleaction table has no userid
   * column.
   */
  @Override
  @Deprecated(since = "2.44")
  @OpenApi.Ignore
  @JsonProperty
  @JsonSerialize(using = UserPropertyTransformer.JacksonSerialize.class)
  @JsonDeserialize(using = UserPropertyTransformer.JacksonDeserialize.class)
  @PropertyTransformer(UserPropertyTransformer.class)
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public User getUser() {
    return null;
  }

  /**
   * ProgramRuleAction does not support created by, the programruleaction table has no userid
   * column.
   */
  @Override
  @Deprecated(since = "2.44")
  public void setUser(User user) {
    // Not supported
  }

  /** ProgramRuleAction does not support sharing. */
  @Override
  @Deprecated(since = "2.44")
  public void setOwner(String owner) {
    // Not supported
  }

  /**
   * ProgramRuleAction does not support sharing: there is no sharing column, so writes through the
   * returned object are discarded.
   */
  @Override
  @Deprecated(since = "2.44")
  @Sortable(value = false)
  @Gist(included = Include.FALSE)
  @JsonProperty
  @JacksonXmlProperty(namespace = DxfNamespaces.DXF_2_0)
  public Sharing getSharing() {
    return Sharing.empty();
  }

  /** ProgramRuleAction does not support sharing. */
  @Override
  @Deprecated(since = "2.44")
  public void setSharing(Sharing sharing) {
    // Not supported
  }

  /** ProgramRuleAction does not support attribute values. */
  @Override
  @Deprecated(since = "2.44")
  @OpenApi.Property(BaseIdentifiableObject.AttributeValue[].class)
  @JsonProperty("attributeValues")
  @JsonDeserialize(using = AttributeValuesDeserializer.class)
  @JsonSerialize(using = AttributeValuesSerializer.class)
  public AttributeValues getAttributeValues() {
    return AttributeValues.empty();
  }

  /** ProgramRuleAction does not support attribute values. */
  @Override
  @Deprecated(since = "2.44")
  public void setAttributeValues(AttributeValues attributeValues) {
    // Not supported
  }

  /** ProgramRuleAction does not support attribute values. */
  @Override
  @Deprecated(since = "2.44")
  public void addAttributeValue(String attributeUid, String value) {
    // Not supported
  }

  /** ProgramRuleAction does not support attribute values. */
  @Override
  @Deprecated(since = "2.44")
  public void removeAttributeValue(String attributeId) {
    // Not supported
  }
}
