package org.jahia.modules.jcroauthprovider.impl;

import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * One row of the group mapping table of the JCR mapper: a value that the identity provider sends, and the Jahia
 * group it maps to. The table is stored as a JSON array, such as
 * {@code [{"value":"A","group":"editors","scope":"server"}]}.
 */
final class GroupMappingRow {

    /**
     * Where the group of a row lives.
     */
    enum Scope {
        /**
         * A group of the site of the connector.
         */
        SITE,
        /**
         * A server group.
         */
        SERVER
    }

    private static final Logger logger = LoggerFactory.getLogger(GroupMappingRow.class);

    private final String value;
    private final String group;
    private final Scope scope;

    GroupMappingRow(String value, String group, Scope scope) {
        this.value = value;
        this.group = group;
        this.scope = scope;
    }

    String getValue() {
        return value;
    }

    String getGroup() {
        return group;
    }

    Scope getScope() {
        return scope;
    }

    /**
     * Reads the stored table. A row with no value, no group or an unknown scope is skipped with a warning, and a table
     * that is not a JSON array gives no row.
     */
    static List<GroupMappingRow> parse(String json) {
        if (StringUtils.isBlank(json)) {
            return Collections.emptyList();
        }
        JSONArray array;
        try {
            array = new JSONArray(json);
        } catch (JSONException e) {
            logger.warn("The group mapping table of the JCR mapper is not a JSON array, so it maps no group: {}", e.getMessage());
            return Collections.emptyList();
        }
        List<GroupMappingRow> rows = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            GroupMappingRow row = fromJson(array.optJSONObject(i));
            if (row == null) {
                logger.warn("Row {} of the group mapping table of the JCR mapper lacks a value, a group or a valid scope. It is skipped.", i + 1);
            } else {
                rows.add(row);
            }
        }
        return rows;
    }

    private static GroupMappingRow fromJson(JSONObject json) {
        if (json == null) {
            return null;
        }
        String value = StringUtils.trimToNull(json.optString("value", null));
        String group = StringUtils.trimToNull(json.optString("group", null));
        Scope scope = parseScope(json.optString("scope", null));
        if (value == null || group == null || scope == null) {
            return null;
        }
        return new GroupMappingRow(value, group, scope);
    }

    private static Scope parseScope(String scope) {
        if (StringUtils.isBlank(scope)) {
            return Scope.SITE;
        }
        try {
            return Scope.valueOf(scope.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
