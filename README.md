<a href="https://www.jahia.com/">
    <img src="https://www.jahia.com/modules/jahiacom-templates/images/jahia-3x.png" alt="Jahia logo" title="Jahia" align="right" height="60" />
</a>

JCR Auth Provider
======================

This module works with Jahia Authentication and allows you to create(if needed) and connect an user as a result of an open authentication.

### MINIMAL REQUIREMENTS
* Jahia 8.2.3.0 or higher
* Jahia Authentication module 2.0.0
* At least one connector module

### INSTALLATION
Download the jar and deploy it on your instance then activate the module on the site you wish to use.

### WHAT DOES THIS MODULE DO?
It brings the possibility to create a mapping between the data from a connector and the property of JCR user.  
It creates a JCR user if the user does not exist yet.  
It connects the user as a result of the open authentication.

### HOW TO USE IT?
Once you have downloaded Jahia Authentication and at least one connector:
* Go to your `site > site settings > Jahia Authentication`
* In the panel you will see the list of connectors that are available for your site and if you open the card you will see the parameters to fill in order to activate and use it
* You will need to go to the open authentication website and setup an app to get the parameters. Please refer to the documentation on their website
* Once this is done a new button will appear `Actions` and if you click on it you will access to the action modules part
* On this part you can activate as many action modules type mapper as you which but you can only activate one provider
* Create a mapping for the JCR Auth Provider
* Then in edit mode add the connection button of your connector to a page  
* Publish your site
* Your users can now connect using open authentication

### SYNC GROUP MEMBERSHIPS
At each SAML or OpenID Connect login, the JCR Auth Provider can update the Jahia group memberships of the user. The memberships follow the groups that the identity provider sends.

To set it up:
* In the mapping of the JCR Auth Provider, map the attribute that carries the groups to the field `Groups`
* In the table `Group mapping`, click `Add a row` for each value of that attribute that you want to map
* In each row, type the value that the identity provider sends and the name of the Jahia group, then select `Site group` or `Server group`
* Save the mapping

At each login, the user joins each group of the table whose value the identity provider sends, and leaves the other groups of the table. A membership in a group that no row names does not change. A value must match the value of the row exactly, with the same case.

If a login carries no groups attribute, no membership changes and the log shows a warning. Microsoft Entra ID leaves out the groups of a user who is a member of too many groups. If a row names a group that does not exist, Jahia skips the row and the log shows a warning. If Jahia cannot save the memberships, the login fails.

**Security:** a user who can configure the SSO connector of a site (permission `canSetupJahiaAuth`) can map a value to any server group, `administrators` included. This user can give the rights of a server group to any user who signs in through the connector.


## Open-Source

This is an Open-Source module, you can find more details about Open-Source @ Jahia [in this repository](https://github.com/Jahia/open-source).

