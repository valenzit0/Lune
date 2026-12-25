package com.demonlab.lune.ui.activities

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.demonlab.lune.ui.customization.CustomizationTab

class ThemeSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(CustomizationActivity.createIntent(this, CustomizationTab.THEME))
        finish()
    }
}
