package com.trysomethingdifferent.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModelProvider
import com.trysomethingdifferent.app.ui.DifferentApp
import com.trysomethingdifferent.app.ui.DifferentTheme
import com.trysomethingdifferent.app.ui.Paper

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_TrySomethingDifferent)
        super.onCreate(savedInstanceState)
        val barColor = Paper.toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(barColor, barColor),
            navigationBarStyle = SystemBarStyle.light(barColor, barColor),
        )
        val viewModel = ViewModelProvider(this)[AppViewModel::class.java]
        setContent { DifferentTheme { DifferentApp(viewModel) } }
        animateLaunch(savedInstanceState == null, viewModel.state)
    }
}
