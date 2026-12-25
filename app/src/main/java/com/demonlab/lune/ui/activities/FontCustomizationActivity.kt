package com.demonlab.lune.ui.activities

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.demonlab.lune.ui.customization.CustomizationTab

class FontCustomizationActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(CustomizationActivity.createIntent(this, CustomizationTab.FONT))
        finish()
    }
}
