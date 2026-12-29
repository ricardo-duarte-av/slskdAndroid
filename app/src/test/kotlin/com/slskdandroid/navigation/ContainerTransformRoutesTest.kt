package com.slskdandroid.navigation

import com.slskdandroid.feature.browse.api.BROWSE_ROUTE
import com.slskdandroid.feature.browse.api.BROWSE_USER_ROUTE
import com.slskdandroid.feature.chat.api.CHAT_USER_ROUTE
import com.slskdandroid.feature.downloads.api.DOWNLOADS_ROUTE
import com.slskdandroid.feature.search.api.SEARCH_DETAIL_ROUTE
import com.slskdandroid.feature.search.api.SEARCH_ROUTE
import com.slskdandroid.feature.settings.api.SETTINGS_ROUTE
import com.slskdandroid.feature.uploads.api.UPLOADS_ROUTE
import com.slskdandroid.feature.users.api.USERS_USER_ROUTE
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which destination changes run as container transforms (vs. fade-through) — see [isContainerTransform]. */
class ContainerTransformRoutesTest {

    @Test
    fun `settings transforms from and to any screen`() {
        assertTrue(isContainerTransform(DOWNLOADS_ROUTE, SETTINGS_ROUTE))
        assertTrue(isContainerTransform(SETTINGS_ROUTE, DOWNLOADS_ROUTE))
    }

    @Test
    fun `search list and results transform both ways`() {
        assertTrue(isContainerTransform(SEARCH_ROUTE, SEARCH_DETAIL_ROUTE))
        assertTrue(isContainerTransform(SEARCH_DETAIL_ROUTE, SEARCH_ROUTE))
    }

    @Test
    fun `peer pages transform from a peer row`() {
        assertTrue(isContainerTransform(SEARCH_DETAIL_ROUTE, USERS_USER_ROUTE))
        assertTrue(isContainerTransform(DOWNLOADS_ROUTE, BROWSE_USER_ROUTE))
        assertTrue(isContainerTransform(UPLOADS_ROUTE, CHAT_USER_ROUTE))
    }

    @Test
    fun `plain section switches fade through`() {
        assertFalse(isContainerTransform(DOWNLOADS_ROUTE, UPLOADS_ROUTE))
        assertFalse(isContainerTransform(SEARCH_ROUTE, BROWSE_ROUTE))
        assertFalse(isContainerTransform(null, SEARCH_ROUTE))
    }
}
