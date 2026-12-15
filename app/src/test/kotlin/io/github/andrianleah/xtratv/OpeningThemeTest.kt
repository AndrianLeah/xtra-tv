package io.github.andrianleah.xtratv

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.LayerDrawable
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What Android shows from the press on the app's card until the app draws. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class OpeningThemeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun background(theme: Int) = TypedValue().let {
        val themed = ContextThemeWrapper(context, theme)
        themed.theme.resolveAttribute(android.R.attr.windowBackground, it, true)
        if (it.resourceId != 0) themed.getDrawable(it.resourceId) else ColorDrawable(it.data)
    }

    @Test
    fun theAppOpensOnItsMark() {
        val theme = context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), 0).themeResource
        assertEquals(R.style.Theme_XtraTv_Opening, theme)
        assertTrue(background(theme) is LayerDrawable)
    }
}
