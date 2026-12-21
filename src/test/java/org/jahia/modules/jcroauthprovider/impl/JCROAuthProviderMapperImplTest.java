package org.jahia.modules.jcroauthprovider.impl;

import org.jahia.modules.jahiaauth.service.MappedProperty;
import org.jahia.modules.jahiaauth.service.MappedPropertyInfo;
import org.jahia.services.content.decorator.JCRUserNode;
import org.junit.jupiter.api.Test;

import javax.jcr.RepositoryException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class JCROAuthProviderMapperImplTest {

    @Test
    void offersTheGroupsFieldThatTheConfigurationDoesNotList() {
        JCROAuthProviderMapperImpl mapper = new JCROAuthProviderMapperImpl();

        mapper.modified(Map.of("mappings", "ssoLoginId,j:email|email", "mappings.mandatory", "ssoLoginId"));

        List<MappedPropertyInfo> groups = groupsFields(mapper);
        assertEquals(1, groups.size());
        assertEquals("string", groups.get(0).getValueType());
        assertFalse(groups.get(0).isMandatory());
    }

    @Test
    void offersTheGroupsFieldOnceWhenTheConfigurationListsIt() {
        JCROAuthProviderMapperImpl mapper = new JCROAuthProviderMapperImpl();

        mapper.modified(Map.of("mappings", "ssoLoginId,ssoGroups", "mappings.mandatory", "ssoLoginId"));

        assertEquals(1, groupsFields(mapper).size());
    }

    @Test
    void neverWritesTheGroupsOnTheUser() throws RepositoryException {
        JCRUserNode user = mock(JCRUserNode.class);
        Map<String, MappedProperty> mapperResult = new HashMap<>();
        mapperResult.put("j:email", new MappedProperty(new MappedPropertyInfo("j:email", "email", null, false), "jdoe@example.com"));
        mapperResult.put(JCROAuthProviderMapperImpl.GROUPS_FIELD,
                new MappedProperty(new MappedPropertyInfo(JCROAuthProviderMapperImpl.GROUPS_FIELD, "string", null, false), "[A, B]"));

        new JCROAuthProviderMapperImpl().updateUserProperties(user, mapperResult);

        verify(user).setProperty("j:email", "jdoe@example.com");
        verify(user, never()).setProperty(eq(JCROAuthProviderMapperImpl.GROUPS_FIELD), anyString());
    }

    private static List<MappedPropertyInfo> groupsFields(JCROAuthProviderMapperImpl mapper) {
        return mapper.getProperties().stream()
                .filter(p -> JCROAuthProviderMapperImpl.GROUPS_FIELD.equals(p.getName()))
                .collect(Collectors.toList());
    }
}
