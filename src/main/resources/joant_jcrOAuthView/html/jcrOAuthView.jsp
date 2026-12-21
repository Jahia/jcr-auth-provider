<%@ taglib prefix="template" uri="http://www.jahia.org/tags/templateLib" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<%@ taglib prefix="fn" uri="http://java.sun.com/jsp/jstl/functions" %>
<%@ taglib prefix="fmt" uri="http://java.sun.com/jsp/jstl/fmt" %>
<%@ taglib prefix="jcr" uri="http://www.jahia.org/tags/jcr" %>
<%@ taglib prefix="functions" uri="http://www.jahia.org/tags/functions" %>
<%@ taglib prefix="query" uri="http://www.jahia.org/tags/queryLib" %>
<%@ taglib prefix="utility" uri="http://www.jahia.org/tags/utilityLib" %>
<%@ taglib prefix="s" uri="http://www.jahia.org/tags/search" %>
<%--@elvariable id="currentNode" type="org.jahia.services.content.JCRNodeWrapper"--%>
<%--@elvariable id="out" type="java.io.PrintWriter"--%>
<%--@elvariable id="script" type="org.jahia.services.render.scripting.Script"--%>
<%--@elvariable id="scriptInfo" type="java.lang.String"--%>
<%--@elvariable id="workspace" type="java.lang.String"--%>
<%--@elvariable id="renderContext" type="org.jahia.services.render.RenderContext"--%>
<%--@elvariable id="currentResource" type="org.jahia.services.render.Resource"--%>
<%--@elvariable id="url" type="org.jahia.services.render.URLGenerator"--%>

<template:addResources type="javascript" resources="i18n/jcr-auth-provider-i18n_${renderContext.UILocale}.js" var="i18nJSFile"/>
<c:if test="${empty i18nJSFile}">
    <template:addResources type="javascript" resources="i18n/jcr-auth-provider-i18n_en.js"/>
</c:if>

<template:addResources type="javascript" resources="jcr-auth-provider/jcr-mapper-controller.js"/>

<md-card ng-controller="JCROAuthProviderController as jcrOAuthProvider" class="ng-cloak">
    <div layout="row">
        <md-card-title flex>
            <md-card-title-text>
                <span class="md-headline" message-key="joant_jcrOAuthView"></span>
            </md-card-title-text>
        </md-card-title>
        <div flex layout="row" layout-align="end center">
            <md-button class="md-icon-button" ng-click="jcrOAuthProvider.toggleCard()">
                <md-tooltip md-direction="top">
                    <span message-key="joant_jcrOAuthView.tooltip.toggleSettings"></span>
                </md-tooltip>
                <md-icon ng-show="!jcrOAuthProvider.expandedCard">
                    keyboard_arrow_down
                </md-icon>
                <md-icon ng-show="jcrOAuthProvider.expandedCard">
                    keyboard_arrow_up
                </md-icon>
            </md-button>
        </div>
    </div>

    <md-card-content ng-show="jcrOAuthProvider.expandedCard">

        <div class="md-subhead joa-description">
            <span message-key="joant_jcrOAuthView.message.description1"></span>
            <br />
            <span message-key="joant_jcrOAuthView.message.description2"></span>
            <br />
            <span message-key="joant_jcrOAuthView.message.description3"></span>
        </div>

        <div layout="row" layout-align="space-between center">
            <md-switch ng-model="jcrOAuthProvider.enabled" flex="50px">
                <span message-key="joant_jcrOAuthView.label.activate"></span>
            </md-switch>

            <md-input-container flex="100px" style="margin: 0 50px;">
                <label message-key="joant_jcrOAuthView.label.createUserAtSiteLevel"></label>
                <md-select ng-model="jcrOAuthProvider.createUserAtSiteLevel">
                    <md-option value="false">
                        <span message-key="joant_jcrOAuthView.label.createUserAtSiteLevel.server"></span>
                    </md-option>
                    <md-option value="true">
                        <span message-key="joant_jcrOAuthView.label.createUserAtSiteLevel.site"></span>
                    </md-option>
                    <md-option value="none">
                        <span message-key="joant_jcrOAuthView.label.createUserAtSiteLevel.none"></span>
                    </md-option>
                </md-select>
            </md-input-container>

            <md-input-container flex="auto">
                <label message-key="joant_jcrOAuthView.label.fieldFromConnector"></label>
                <md-select ng-model="jcrOAuthProvider.selectedPropertyFromConnector" ng-change="jcrOAuthProvider.addMapping()">
                    <md-optgroup>
                        <md-option ng-repeat="connectorProperty in jcrOAuthProvider.connectorProperties | orderBy:jcrOAuthProvider.orderByConnector" ng-value="connectorProperty" val="{{connectorProperty.name}}">
                            {{ jcrOAuthProvider.getConnectorI18n(connectorProperty.name) }}
                        </md-option>
                    </md-optgroup>
                </md-select>
            </md-input-container>
        </div>


        <section ng-show="jcrOAuthProvider.mapping.length > 0">
            <hr />
            <div layout="row" ng-repeat="mapped in jcrOAuthProvider.mapping track by $index" layout-align="start center">
                <div flex="45" ng-if="mapped.editable">
                    <input ng-model="mapped.connector.name"/>
                </div>
                <div flex="45" ng-if="!mapped.editable">
                    {{ jcrOAuthProvider.getConnectorI18n(mapped.connector.name) }}
                </div>
                <div flex="45" layout="row">
                    <md-input-container flex>
                        <label message-key="joant_jcrOAuthView.label.fieldFromMapper"></label>
                        <md-select ng-if="!mapped.editable" ng-model="mapped.mapper" ng-model-options="{trackBy: '$value.name'}">
                            <md-optgroup>
                                <md-option ng-repeat="mapperProperty in jcrOAuthProvider.mapperProperties | selectable:{mapping:jcrOAuthProvider.mapping,key:'mapper',selected:mapped.mapper} | typeMatch:mapped.connector.valueType | orderBy:jcrOAuthProvider.orderByMapper" ng-value="mapperProperty" val="{{mapperProperty.name}}">
                                    {{ jcrOAuthProvider.getMapperI18n(mapperProperty.name) }} <span ng-if="mapperProperty.mandatory" class="joa-mandatory-property" message-key="joant_jcrOAuthView.label.mandatory"></span>
                                </md-option>
                            </md-optgroup>
                        </md-select>
                        <md-select ng-if="mapped.editable" ng-model="mapped.mapper" ng-model-options="{trackBy: '$value.name'}">
                            <md-optgroup>
                                <md-option ng-repeat="mapperProperty in jcrOAuthProvider.mapperProperties | selectable:{mapping:jcrOAuthProvider.mapping,key:'mapper',selected:mapped.mapper} | orderBy:jcrOAuthProvider.orderByMapper" ng-value="mapperProperty" val="{{mapperProperty.name}}">
                                    {{ jcrOAuthProvider.getMapperI18n(mapperProperty.name) }} (<span message-key="joant_jcrOAuthView.label.expectedType"></span> {{ mapperProperty.valueType }}) <span ng-if="mapperProperty.mandatory" class="joa-mandatory-property" message-key="joant_jcrOAuthView.label.mandatory"></span>
                                </md-option>
                            </md-optgroup>
                        </md-select>
                    </md-input-container>
                </div>
                <div flex="10" layout="row" layout-align="end center">
                    <md-button class="md-icon-button"
                               ng-class="{ 'md-warn': hover }"
                               ng-mouseenter="hover = true"
                               ng-mouseleave="hover = false"
                               ng-click="jcrOAuthProvider.removeMapping($index)">
                        <md-tooltip md-direction="left">
                            <span message-key="joant_jcrOAuthView.tooltip.removeMappedField"></span>
                        </md-tooltip>
                        <md-icon>remove_circle_outline</md-icon>
                    </md-button>
                </div>
            </div>
        </section>

        <section ng-show="jcrOAuthProvider.isGroupsMapped()" data-sel-role="groupMapping">
            <hr />
            <div class="md-title" message-key="joant_jcrOAuthView.label.groupMapping"></div>
            <div class="md-subhead joa-description">
                <span message-key="joant_jcrOAuthView.message.groupMappingDescription"></span>
            </div>
            <div layout="row" ng-repeat="row in jcrOAuthProvider.groupMapping track by $index" layout-align="start center">
                <md-input-container flex="40">
                    <label message-key="joant_jcrOAuthView.label.identityProviderValue"></label>
                    <input ng-model="row.value" data-sel-role="groupMappingValue"/>
                </md-input-container>
                <md-input-container flex="30">
                    <label message-key="joant_jcrOAuthView.label.jahiaGroup"></label>
                    <input ng-model="row.group" data-sel-role="groupMappingGroup"/>
                </md-input-container>
                <md-input-container flex="20">
                    <md-select ng-model="row.scope" aria-label="scope" data-sel-role="groupMappingScope">
                        <md-option value="site">
                            <span message-key="joant_jcrOAuthView.label.groupScope.site"></span>
                        </md-option>
                        <md-option value="server">
                            <span message-key="joant_jcrOAuthView.label.groupScope.server"></span>
                        </md-option>
                    </md-select>
                </md-input-container>
                <div flex="10" layout="row" layout-align="end center">
                    <md-button class="md-icon-button"
                               ng-class="{ 'md-warn': hover }"
                               ng-mouseenter="hover = true"
                               ng-mouseleave="hover = false"
                               ng-click="jcrOAuthProvider.removeGroupMappingRow($index)">
                        <md-tooltip md-direction="left">
                            <span message-key="joant_jcrOAuthView.tooltip.removeGroupMappingRow"></span>
                        </md-tooltip>
                        <md-icon>remove_circle_outline</md-icon>
                    </md-button>
                </div>
            </div>
            <md-button class="md-primary" message-key="joant_jcrOAuthView.label.addRow" data-sel-role="addGroupMappingRow"
                       ng-click="jcrOAuthProvider.addGroupMappingRow()">
            </md-button>
        </section>

        <md-card-actions layout="row" layout-align="end center">
            <md-button class="md-accent" message-key="joant_jcrOAuthView.label.save" data-sel-role="saveMappings"
                       ng-click="jcrOAuthProvider.saveMapperSettings()">
            </md-button>
        </md-card-actions>
    </md-card-content>
</md-card>
