package org.jahia.modules.jcroauthprovider.impl;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GroupMappingRowTest {

    @Test
    void readsTheValueTheGroupAndTheScopeOfEachRow() {
        List<GroupMappingRow> rows = GroupMappingRow.parse(
                "[{\"value\":\"A\",\"group\":\"editors\",\"scope\":\"server\"},{\"value\":\"B\",\"group\":\"reviewers\",\"scope\":\"site\"}]");

        assertEquals(2, rows.size());
        assertEquals("A", rows.get(0).getValue());
        assertEquals("editors", rows.get(0).getGroup());
        assertEquals(GroupMappingRow.Scope.SERVER, rows.get(0).getScope());
        assertEquals(GroupMappingRow.Scope.SITE, rows.get(1).getScope());
    }

    @Test
    void takesARowWithNoScopeAsASiteGroup() {
        List<GroupMappingRow> rows = GroupMappingRow.parse("[{\"value\":\"A\",\"group\":\"editors\"}]");

        assertEquals(GroupMappingRow.Scope.SITE, rows.get(0).getScope());
    }

    @Test
    void trimsTheValueAndTheGroupThatTheAdministratorTyped() {
        GroupMappingRow row = GroupMappingRow.parse("[{\"value\":\" A \",\"group\":\" editors \",\"scope\":\"site\"}]").get(0);

        assertEquals("A", row.getValue());
        assertEquals("editors", row.getGroup());
    }

    @Test
    void skipsARowWithNoValueNoGroupOrAnUnknownScope() {
        List<GroupMappingRow> rows = GroupMappingRow.parse("[{\"group\":\"editors\"},{\"value\":\"A\",\"group\":\" \"},"
                + "{\"value\":\"A\",\"group\":\"editors\",\"scope\":\"planet\"},\"text\",{\"value\":\"B\",\"group\":\"reviewers\"}]");

        assertEquals(1, rows.size());
        assertEquals("B", rows.get(0).getValue());
    }

    @Test
    void givesNoRowForAnEmptyOrUnreadableTable() {
        assertTrue(GroupMappingRow.parse(null).isEmpty());
        assertTrue(GroupMappingRow.parse(" ").isEmpty());
        assertTrue(GroupMappingRow.parse("{\"value\":\"A\"}").isEmpty());
        assertTrue(GroupMappingRow.parse("not json").isEmpty());
    }
}
