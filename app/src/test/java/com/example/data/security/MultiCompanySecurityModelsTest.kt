package com.example.data.security

import com.example.data.workspace.WorkspaceInfo
import com.example.data.workspace.WorkspaceMember
import com.example.data.workspace.WorkspaceRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiCompanySecurityModelsTest {

    @Test
    fun inviteTokenGenerator_producesHighEntropyUrlSafeTokens() {
        val token1 = HighEntropyInviteTokenGenerator.generate()
        val token2 = HighEntropyInviteTokenGenerator.generate()

        assertTrue("Token length must be >= 16", token1.length >= 16)
        assertTrue("Token must pass validity check", HighEntropyInviteTokenGenerator.isValidToken(token1))
        assertTrue("Second token must pass validity check", HighEntropyInviteTokenGenerator.isValidToken(token2))
        assertNotEquals("Consecutive tokens must not collide", token1, token2)
        assertFalse("Short 6-char legacy codes must fail high-entropy check", HighEntropyInviteTokenGenerator.isValidToken("ALPHA9"))
    }

    @Test
    fun legacyRoleMapper_neverAutoConvertsSuperuserToCompanyAdmin() {
        val superuserMember = WorkspaceMember(
            uid = "u_super",
            workspaceId = "ws_1",
            email = "super@site.com",
            displayName = "Site Superuser",
            role = WorkspaceRole.SUPERUSER.storageValue,
            status = "APPROVED"
        )
        assertNull(
            "SUPERUSER must never be automatically converted to COMPANY_ADMIN",
            LegacyToMultiCompanyMigrationMapper.planSiteMemberMapping(
                member = superuserMember,
                companyId = "cmp_ws_1",
                siteId = "site_ws_1",
                assignedByUid = "platform_admin"
            )
        )

        val wsPlan = LegacyToMultiCompanyMigrationMapper.planWorkspaceMapping(
            WorkspaceInfo(
                id = "ws_1",
                ownerUid = "u_super",
                companyName = "Apex Cleanroom",
                siteName = "Plant Alpha",
                siteLocation = "Pune"
            )
        )
        assertTrue("Workspace migration must require manual Superuser assignment", wsPlan.requiresManualSuperuserAssignment)
    }

    @Test
    fun legacyRoleMapper_preservesFirstAiderAndSiteRoles() {
        val manager = LegacyToMultiCompanyMigrationMapper.planSiteMemberMapping(
            member = WorkspaceMember(uid = "u_mgr", workspaceId = "ws_1", email = "mgr@site.com", displayName = "Mgr", role = "MANAGER", status = "APPROVED"),
            companyId = "cmp_ws_1",
            siteId = "site_ws_1",
            assignedByUid = "admin_1"
        )
        assertEquals(PlatformRole.EHS_MANAGER.storageValue, manager?.role)

        val officer = LegacyToMultiCompanyMigrationMapper.planSiteMemberMapping(
            member = WorkspaceMember(uid = "u_off", workspaceId = "ws_1", email = "off@site.com", displayName = "Off", role = "OFFICER", status = "APPROVED"),
            companyId = "cmp_ws_1",
            siteId = "site_ws_1",
            assignedByUid = "admin_1"
        )
        assertEquals(PlatformRole.SAFETY_OFFICER.storageValue, officer?.role)

        val firstAider = LegacyToMultiCompanyMigrationMapper.planSiteMemberMapping(
            member = WorkspaceMember(uid = "u_fa", workspaceId = "ws_1", email = "fa@site.com", displayName = "FA", role = "FIRST_AIDER", status = "APPROVED"),
            companyId = "cmp_ws_1",
            siteId = "site_ws_1",
            assignedByUid = "admin_1"
        )
        assertEquals(PlatformRole.SAFETY_OFFICER.storageValue, firstAider?.role)
        assertTrue(firstAider?.capabilities?.contains("FIRST_AIDER") == true)
        assertTrue(firstAider?.canLogFirstAid == true)
        assertTrue(firstAider?.hasFirstAidCapability == true)
    }

    @Test
    fun platformRole_preventsAdminEscalationInAssignableLists() {
        assertFalse(PlatformRole.companyAdminAssignableSiteRoles.contains(PlatformRole.PLATFORM_SUPER_ADMIN))
        assertFalse(PlatformRole.companyAdminAssignableSiteRoles.contains(PlatformRole.COMPANY_ADMIN))
        assertTrue(PlatformRole.companyAdminAssignableSiteRoles.contains(PlatformRole.EHS_MANAGER))
        assertFalse(PlatformRole.ehsManagerAssignableSiteRoles.contains(PlatformRole.EHS_MANAGER))
        assertTrue(PlatformRole.VIEWER.isReadOnly)
    }
}
