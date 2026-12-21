package org.jahia.modules.jcroauthprovider.impl;

import org.apache.commons.lang3.StringUtils;
import org.jahia.api.usermanager.JahiaUserManagerService;
import org.jahia.exceptions.JahiaRuntimeException;
import org.jahia.modules.jahiaauth.service.ConnectorConfig;
import org.jahia.modules.jahiaauth.service.ConnectorResultProcessor;
import org.jahia.modules.jahiaauth.service.JahiaAuthConstants;
import org.jahia.modules.jahiaauth.service.MapperConfig;
import org.jahia.modules.jahiaauth.service.Mapping;
import org.jahia.services.content.JCRSessionWrapper;
import org.jahia.services.content.JCRTemplate;
import org.jahia.services.content.decorator.JCRGroupNode;
import org.jahia.services.content.decorator.JCRUserNode;
import org.jahia.services.usermanager.JahiaGroupManagerService;
import org.json.JSONArray;
import org.json.JSONObject;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.jcr.RepositoryException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Syncs the Jahia group memberships of a user at SSO login, from the attribute that the JCR mapper maps to its Groups
 * field. It runs after the mappers, so the user exists, and it gets the raw attribute, so a list stays a list.
 * <p>
 * The groups that the mapping table names are the managed groups. The user joins each managed group whose value the
 * identity provider sends, and leaves the other managed groups. A membership in any other group never changes.
 * <p>
 * When the memberships cannot be saved, the processor throws, and the login fails.
 */
@Component(service = ConnectorResultProcessor.class, immediate = true)
public class GroupSyncProcessor implements ConnectorResultProcessor {

    static final String GROUP_MAPPING_PROPERTY = "groupMapping";
    private static final String MEMBERS_NODE = "j:members";

    private final Logger logger;

    @Reference
    private JahiaUserManagerService userManagerService;

    @Reference
    private JahiaGroupManagerService groupManagerService;

    @Reference
    private JCRTemplate jcrTemplate;

    public GroupSyncProcessor() {
        this.logger = LoggerFactory.getLogger(GroupSyncProcessor.class);
    }

    GroupSyncProcessor(JahiaUserManagerService userManagerService, JahiaGroupManagerService groupManagerService,
                       JCRTemplate jcrTemplate, Logger logger) {
        this.userManagerService = userManagerService;
        this.groupManagerService = groupManagerService;
        this.jcrTemplate = jcrTemplate;
        this.logger = logger;
    }

    @Override
    public void execute(ConnectorConfig connectorConfig, Map<String, Object> results) {
        MapperConfig mapper = connectorConfig.getMapper(JCROAuthProviderMapperImpl.MAPPER_SERVICE_NAME);
        if (mapper == null || !mapper.isActive()) {
            return;
        }
        String groupsAttribute = connectorPropertyMappedTo(mapper, JCROAuthProviderMapperImpl.GROUPS_FIELD);
        if (groupsAttribute == null) {
            return;
        }
        List<GroupMappingRow> rows = GroupMappingRow.parse(mapper.getProperty(GROUP_MAPPING_PROPERTY));
        if (rows.isEmpty()) {
            logger.debug("Connector {}: the group mapping table is empty, so no membership changes.", connectorConfig.getConnectorName());
            return;
        }
        String loginAttribute = connectorPropertyMappedTo(mapper, JahiaAuthConstants.SSO_LOGIN);
        Object login = loginAttribute == null ? null : results.get(loginAttribute);
        if (login == null || StringUtils.isBlank(String.valueOf(login))) {
            return;
        }
        String userId = String.valueOf(login);
        Object groups = results.get(groupsAttribute);
        if (groups == null || JSONObject.NULL.equals(groups)) {
            logger.warn("Connector {}: the login of {} carries no attribute {}, which the JCR mapper maps to Groups. No group membership changes.",
                    connectorConfig.getConnectorName(), userId, groupsAttribute);
            return;
        }
        Set<String> values = valuesOf(groups);
        String siteKey = connectorConfig.getSiteKey();
        try {
            jcrTemplate.doExecuteWithSystemSession(session -> {
                syncMemberships(session, userId, siteKey, rows, values);
                return null;
            });
        } catch (RepositoryException e) {
            throw new JahiaRuntimeException("Cannot sync the group memberships of " + userId, e);
        }
    }

    private void syncMemberships(JCRSessionWrapper session, String userId, String siteKey, List<GroupMappingRow> rows,
                                 Set<String> values) throws RepositoryException {
        JCRUserNode user = userManagerService.lookupUser(userId, session);
        if (user == null) {
            user = userManagerService.lookupUser(userId, siteKey, session);
        }
        if (user == null) {
            logger.debug("User {} does not exist, so no group membership changes.", userId);
            return;
        }

        Map<String, JCRGroupNode> managedGroups = new LinkedHashMap<>();
        Set<String> wantedGroups = new HashSet<>();
        for (GroupMappingRow row : rows) {
            JCRGroupNode group = lookupGroup(row, siteKey, session);
            if (group == null) {
                continue;
            }
            managedGroups.put(group.getPath(), group);
            if (values.contains(row.getValue())) {
                wantedGroups.add(group.getPath());
            }
        }

        boolean changed = false;
        String memberPath = MEMBERS_NODE + user.getPath();
        for (JCRGroupNode group : managedGroups.values()) {
            boolean member = group.hasNode(memberPath);
            boolean wanted = wantedGroups.contains(group.getPath());
            if (wanted && !member) {
                group.addMember(user);
                logger.info("User {} joins group {}, as the identity provider sends it.", userId, group.getPath());
                changed = true;
            } else if (!wanted && member) {
                group.removeMember(user);
                logger.info("User {} leaves group {}, as the identity provider no longer sends it.", userId, group.getPath());
                changed = true;
            }
        }
        if (changed) {
            session.save();
        }
    }

    private JCRGroupNode lookupGroup(GroupMappingRow row, String siteKey, JCRSessionWrapper session) {
        boolean siteGroup = row.getScope() == GroupMappingRow.Scope.SITE;
        if (siteGroup && siteKey == null) {
            logger.warn("Site group {} has no site, as the connector has none. The row of value {} is skipped.", row.getGroup(), row.getValue());
            return null;
        }
        JCRGroupNode group = groupManagerService.lookupGroup(siteGroup ? siteKey : null, row.getGroup(), session);
        if (group == null) {
            logger.warn("Group {} does not exist{}. The row of value {} is skipped.", row.getGroup(),
                    siteGroup ? " on site " + siteKey : " on the server", row.getValue());
        }
        return group;
    }

    private static String connectorPropertyMappedTo(MapperConfig mapper, String field) {
        for (Mapping mapping : mapper.getMappings()) {
            if (field.equals(mapping.getMappedProperty())) {
                return mapping.getConnectorProperty();
            }
        }
        return null;
    }

    /**
     * The values of the groups attribute, compared as exact strings: a list, a JSON array, an array, or a single value.
     */
    static Set<String> valuesOf(Object attribute) {
        Set<String> values = new HashSet<>();
        if (attribute instanceof JSONArray) {
            JSONArray array = (JSONArray) attribute;
            for (int i = 0; i < array.length(); i++) {
                addValue(values, array.opt(i));
            }
        } else if (attribute instanceof Iterable) {
            for (Object item : (Iterable<?>) attribute) {
                addValue(values, item);
            }
        } else if (attribute instanceof Object[]) {
            for (Object item : (Object[]) attribute) {
                addValue(values, item);
            }
        } else {
            addValue(values, attribute);
        }
        return values;
    }

    private static void addValue(Set<String> values, Object item) {
        if (item != null && !JSONObject.NULL.equals(item)) {
            values.add(String.valueOf(item));
        }
    }
}
