package com.example.data.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiCompanyTenantLogicTest {

    @Test
    fun companyInviteParser_parsesCombinedAndDeepLinkAndRejectsLowEntropy() {
        val token = HighEntropyInviteTokenGenerator.generate(24)
        val shareable = CompanyInviteParser.formatShareableCode("cmp_acme_123", token)
        val parsedCombined = CompanyInviteParser.parseCombinedOrSeparate(shareable)
        assertNotNull(parsedCombined)
        assertEquals("cmp_acme_123", parsedCombined?.companyId)
        assertEquals(token, parsedCombined?.token)

        val parsedExplicit = CompanyInviteParser.parseCombinedOrSeparate("cmp_acme_123", token)
        assertNotNull(parsedExplicit)
        assertEquals("cmp_acme_123", parsedExplicit?.companyId)
        assertEquals(token, parsedExplicit?.token)

        val parsedDeepLink = CompanyInviteParser.parseCombinedOrSeparate(
            "sentinelsafe://invite?companyId=cmp_acme_123&token=$token"
        )
        assertNotNull(parsedDeepLink)
        assertEquals("cmp_acme_123", parsedDeepLink?.companyId)
        assertEquals(token, parsedDeepLink?.token)

        // Reject short/guessable legacy-style 6-character codes in multi-company invite parser
        assertNull(CompanyInviteParser.parseCombinedOrSeparate("cmp_acme_123:SAFE26"))
        assertNull(CompanyInviteParser.parseCombinedOrSeparate("bad company id", token))
    }

    @Test
    fun activeTenantContext_enforcesViewerReadOnlyAndFirstAiderLabel() {
        val company = CompanyProfile(id = "cmp_1", companyName = "Acme EHS", displayName = "Acme Safety")
        val site = CompanySiteProfile(id = "site_1", companyId = "cmp_1", siteName = "North Plant")

        val viewerMode = ActiveTenantContext.MultiCompanySiteMode(
            company = company,
            site = site,
            role = PlatformRole.VIEWER,
            hasFirstAidCapability = false
        )
        assertTrue(viewerMode.isReadOnly)
        assertEquals("Viewer", viewerMode.displayRoleLabel)

        val firstAiderOfficer = ActiveTenantContext.MultiCompanySiteMode(
            company = company,
            site = site,
            role = PlatformRole.SAFETY_OFFICER,
            hasFirstAidCapability = true
        )
        assertFalse(firstAiderOfficer.isReadOnly)
        assertEquals("Safety Officer · First Aider", firstAiderOfficer.displayRoleLabel)
    }

    @Test
    fun authorizedSiteEntry_isolatesLegacyAndMultiCompanyCompositeKeys() {
        val legacy = AuthorizedSiteEntry(
            isLegacyWorkspace = true,
            companyId = "ws_1",
            companyName = "Legacy Org",
            siteId = "ws_1",
            siteName = "Plant A",
            siteLocation = "Mumbai",
            role = PlatformRole.EHS_MANAGER,
            legacyRoleLabel = "Site Manager"
        )
        val saas = AuthorizedSiteEntry(
            isLegacyWorkspace = false,
            companyId = "cmp_1",
            companyName = "Acme",
            siteId = "ws_1",
            siteName = "Plant A",
            siteLocation = "Mumbai",
            role = PlatformRole.SAFETY_OFFICER,
            hasFirstAidCapability = true
        )

        assertEquals("legacy:ws_1", legacy.compositeKey)
        assertEquals("saas:cmp_1:ws_1", saas.compositeKey)
        assertEquals("Site Manager", legacy.effectiveRoleLabel)
        assertEquals("Safety Officer · First Aider", saas.effectiveRoleLabel)
    }

    @Test
    fun ehsCollectionSpec_coversAllFourteenMultiCompanyCollections() {
        val names = EhsCollectionSpec.entries.map { it.collectionName }.toSet()
        assertEquals(14, names.size)
        assertTrue("observations" in names)
        assertTrue("firstAidRecords" in names)
        assertTrue("incidents" in names)
        assertTrue("safetyDocuments" in names)
        assertTrue("siteReferenceDocuments" in names)
    }

    @Test
    fun companyAdminAssignableRoles_neverIncludeAdminEscalationRoles() {
        val assignable = PlatformRole.companyAdminAssignableSiteRoles
        assertFalse(PlatformRole.PLATFORM_SUPER_ADMIN in assignable)
        assertFalse(PlatformRole.COMPANY_ADMIN in assignable)
        assertTrue(PlatformRole.EHS_MANAGER in assignable)
        assertTrue(PlatformRole.SAFETY_OFFICER in assignable)
        assertTrue(PlatformRole.VIEWER in assignable)
    }
}
