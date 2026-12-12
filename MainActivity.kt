package com.photodocpro.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.photodocpro.app.ui.AppRoot
import com.photodocpro.app.ui.theme.PhotoDocTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PhotoDocTheme {
                AppRoot()
            }
        }
    }
}
