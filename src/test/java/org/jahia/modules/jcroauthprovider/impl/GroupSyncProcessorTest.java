package org.jahia.modules.jcroauthprovider.impl;

import org.jahia.api.usermanager.JahiaUserManagerService;
import org.jahia.exceptions.JahiaRuntimeException;
import org.jahia.modules.jahiaauth.service.ConnectorConfig;
import org.jahia.modules.jahiaauth.service.Settings;
import org.jahia.services.content.JCRCallback;
import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.content.JCRSessionWrapper;
import org.jahia.services.content.JCRTemplate;
import org.jahia.services.content.decorator.JCRGroupNode;
import org.jahia.services.content.decorator.JCRUserNode;
import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;

import javax.jcr.RepositoryException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class GroupSyncProcessorTest {

    private static final String SITE = "mysite";
    private static final String CONNECTOR = "Saml";
    private static final String LOGIN_ATTRIBUTE = "nameID";
    private static final String GROUPS_ATTRIBUTE = "groups";
    private static final String USER_PATH = "/users/ab/cd/ef/jdoe";
    private static final String ROW_A = row("A", "editors", "server");
    private static final String ROW_B = row("B", "reviewers", "site");

    private final Map<String, Set<String>> members = new HashMap<>();
    private JahiaGroupManagerService groupManager;
    private JCRTemplate jcrTemplate;
    private JCRSessionWrapper session;
    private Logger logger;
    private JCRGroupNode translators;
    private GroupSyncProcessor processor;

    @BeforeEach
    void setUp() throws RepositoryException {
        JahiaUserManagerService userManager = mock(JahiaUserManagerService.class);
        groupManager = mock(JahiaGroupManagerService.class);
        jcrTemplate = mock(JCRTemplate.class);
        session = mock(JCRSessionWrapper.class);
        logger = mock(Logger.class);

        JCRUserNode user = mock(JCRUserNode.class);
        when(user.getPath()).thenReturn(USER_PATH);
        when(userManager.lookupUser("jdoe", session)).thenReturn(user);
        JCRUserNode siteUser = mock(JCRUserNode.class);
        when(siteUser.getPath()).thenReturn("/sites/" + SITE + "/users/sjoe");
        when(userManager.lookupUser("sjoe", SITE, session)).thenReturn(siteUser);
        when(jcrTemplate.doExecuteWithSystemSession(any())).thenAnswer(invocation ->
                invocation.<JCRCallback<?>>getArgument(0).doInJCR(session));

        group(null, "editors", "/groups/editors");
        group(SITE, "reviewers", "/sites/" + SITE + "/groups/reviewers");
        translators = group(SITE, "translators", "/sites/" + SITE + "/groups/translators");

        processor = new GroupSyncProcessor(userManager, groupManager, jcrTemplate, logger);
    }

    @Test
    void case1JoinsTheGroupOfASentValue() throws RepositoryException {
        processor.execute(connector(true, ROW_A, ROW_B), login("jdoe", Collections.singletonList("A")));

        assertEquals(Set.of("editors"), groupsOf(USER_PATH));
        verify(session).save();
    }

    @Test
    void case2LeavesTheGroupOfAValueNoLongerSent() {
        join("editors", USER_PATH);
        join("reviewers", USER_PATH);

        processor.execute(connector(true, ROW_A, ROW_B), login("jdoe", Collections.singletonList("B")));

        assertEquals(Set.of("reviewers"), groupsOf(USER_PATH));
    }

    @Test
    void case3KeepsAGroupThatNoRowNames() throws RepositoryException {
        join("translators", USER_PATH);

        processor.execute(connector(true, ROW_A, ROW_B), login("jdoe", Collections.singletonList("A")));

        assertEquals(Set.of("editors", "translators"), groupsOf(USER_PATH));
        verify(groupManager, never()).lookupGroup(any(), eq("translators"), any());
        verify(translators, never()).removeMember(any(JCRNodeWrapper.class));
    }

    @Test
    void case4TakesASingleValueAsAOneValueList() {
        processor.execute(connector(true, ROW_A, ROW_B), login("jdoe", "A"));

        assertEquals(Set.of("editors"), groupsOf(USER_PATH));
    }

    @Test
    void case5ChangesNothingAndWarnsWhenTheGroupsAttributeIsMissing() {
        join("editors", USER_PATH);
        Map<String, Object> results = new HashMap<>();
        results.put(LOGIN_ATTRIBUTE, "jdoe");

        processor.execute(connector(true, ROW_A, ROW_B), results);

        assertEquals(Set.of("editors"), groupsOf(USER_PATH));
        verifyNoInteractions(jcrTemplate);
        verify(logger).warn(contains("carries no attribute"), eq(CONNECTOR), eq("jdoe"), eq(GROUPS_ATTRIBUTE));
    }

    @Test
    void case6ChangesNothingForAnUnmappedValue() throws RepositoryException {
        processor.execute(connector(true, ROW_A, ROW_B), login("jdoe", Collections.singletonList("C")));

        assertEquals(Set.of(), groupsOf(USER_PATH));
        verify(session, never()).save();
    }

    @Test
    void case7SkipsAMissingJahiaGroupAndWarns() {
        String rowOfGhosts = row("D", "ghosts", "site");

        assertDoesNotThrow(() -> processor.execute(connector(true, ROW_A, rowOfGhosts),
                login("jdoe", Collections.singletonList("D"))));

        assertEquals(Set.of(), groupsOf(USER_PATH));
        verify(logger).warn(contains("does not exist"), eq("ghosts"), eq(" on site " + SITE), eq("D"));
    }

    @Test
    void case8ChangesNothingWhenNoAttributeIsMappedToGroups() {
        processor.execute(connector(false, ROW_A, ROW_B), login("jdoe", Collections.singletonList("A")));

        assertEquals(Set.of(), groupsOf(USER_PATH));
        verifyNoInteractions(jcrTemplate);
    }

    @Test
    void readsTheJsonArrayOfAnOpenIdConnectClaim() {
        processor.execute(connector(true, ROW_A, ROW_B), login("jdoe", new JSONArray(Arrays.asList("A", "B"))));

        assertEquals(Set.of("editors", "reviewers"), groupsOf(USER_PATH));
    }

    @Test
    void comparesValuesExactly() {
        processor.execute(connector(true, ROW_A, ROW_B), login("jdoe", Arrays.asList("a", "A ", "[A]")));

        assertEquals(Set.of(), groupsOf(USER_PATH));
    }

    @Test
    void keepsAGroupThatAnotherSentValueMapsTo() {
        join("editors", USER_PATH);

        processor.execute(connector(true, ROW_A, row("A2", "editors", "server")), login("jdoe", Collections.singletonList("A2")));

        assertEquals(Set.of("editors"), groupsOf(USER_PATH));
    }

    @Test
    void findsAUserOfTheSiteOfTheConnector() {
        processor.execute(connector(true, ROW_A, ROW_B), login("sjoe", Collections.singletonList("B")));

        assertEquals(Set.of("reviewers"), groupsOf("/sites/" + SITE + "/users/sjoe"));
    }

    @Test
    void changesNothingForAnUnknownUser() throws RepositoryException {
        processor.execute(connector(true, ROW_A, ROW_B), login("nobody", Collections.singletonList("A")));

        verify(groupManager, never()).lookupGroup(any(), anyString(), any());
        verify(session, never()).save();
    }

    @Test
    void changesNothingWhenTheMapperIsInactive() {
        ConnectorConfig connector = connector(true, ROW_A, ROW_B);
        connector.getMapper(JCROAuthProviderMapperImpl.MAPPER_SERVICE_NAME).setActive(false);

        processor.execute(connector, login("jdoe", Collections.singletonList("A")));

        verifyNoInteractions(jcrTemplate);
    }

    @Test
    void failsTheLoginWhenTheMembershipsCannotBeSaved() throws RepositoryException {
        doThrow(new RepositoryException("repository unavailable")).when(session).save();
        ConnectorConfig connector = connector(true, ROW_A, ROW_B);
        Map<String, Object> results = login("jdoe", Collections.singletonList("A"));

        assertThrows(JahiaRuntimeException.class, () -> processor.execute(connector, results));
    }

    private JCRGroupNode group(String siteKey, String name, String path) throws RepositoryException {
        JCRGroupNode group = mock(JCRGroupNode.class);
        Set<String> groupMembers = members.computeIfAbsent(name, k -> new HashSet<>());
        when(group.getPath()).thenReturn(path);
        when(group.hasNode(anyString())).thenAnswer(invocation ->
                groupMembers.contains(invocation.<String>getArgument(0).substring("j:members".length())));
        when(group.addMember(any(JCRNodeWrapper.class))).thenAnswer(invocation -> {
            groupMembers.add(invocation.<JCRNodeWrapper>getArgument(0).getPath());
            return null;
        });
        doAnswer(invocation -> groupMembers.remove(invocation.<JCRNodeWrapper>getArgument(0).getPath()))
                .when(group).removeMember(any(JCRNodeWrapper.class));
        when(groupManager.lookupGroup(siteKey, name, session)).thenReturn(group);
        return group;
    }

    private void join(String group, String userPath) {
        members.get(group).add(userPath);
    }

    private Set<String> groupsOf(String userPath) {
        Set<String> groups = new HashSet<>();
        members.forEach((group, groupMembers) -> {
            if (groupMembers.contains(userPath)) {
                groups.add(group);
            }
        });
        return groups;
    }

    private static Map<String, Object> login(String userId, Object groups) {
        Map<String, Object> results = new HashMap<>();
        results.put(LOGIN_ATTRIBUTE, userId);
        results.put(GROUPS_ATTRIBUTE, groups);
        return results;
    }

    /**
     * A connector of the site whose JCR mapper maps the login, and the groups when asked, stored as the mapper UI
     * stores them.
     */
    private static ConnectorConfig connector(boolean groupsMapped, String... rows) {
        Settings settings = new Settings();
        settings.setSiteKey(SITE);
        String mapper = CONNECTOR + ".mappers." + JCROAuthProviderMapperImpl.MAPPER_SERVICE_NAME + ".";
        List<String> mappings = groupsMapped
                ? Arrays.asList(mapping(LOGIN_ATTRIBUTE, "ssoLoginId"), mapping(GROUPS_ATTRIBUTE, JCROAuthProviderMapperImpl.GROUPS_FIELD))
                : Collections.singletonList(mapping(LOGIN_ATTRIBUTE, "ssoLoginId"));
        Map<String, String> properties = settings.getProperties();
        properties.put(CONNECTOR + ".enabled", "true");
        properties.put(mapper + "enabled", "true");
        properties.put(mapper + "mapping", "[" + String.join(",", mappings) + "]");
        properties.put(mapper + GroupSyncProcessor.GROUP_MAPPING_PROPERTY, "[" + String.join(",", rows) + "]");
        return new ConnectorConfig(settings, CONNECTOR);
    }

    private static String mapping(String connectorProperty, String field) {
        return "{\"connector\":{\"name\":\"" + connectorProperty + "\"},\"mapper\":{\"name\":\"" + field + "\"}}";
    }

    private static String row(String value, String group, String scope) {
        return "{\"value\":\"" + value + "\",\"group\":\"" + group + "\",\"scope\":\"" + scope + "\"}";
    }
}
