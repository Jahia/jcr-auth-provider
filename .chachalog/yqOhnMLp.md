---
# Allowed version bumps: patch, minor, major
jcr-auth-provider: minor
---

Added group sync at SAML and OpenID Connect login, so Jahia group memberships follow the identity provider. Map the attribute that carries the groups to the new Groups field of the JCR mapper, then map each of its values to a Jahia group.
