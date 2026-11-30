package com.heykiki

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.heykiki.ui.ChatApp
import com.heykiki.ui.ChatViewModel
import com.heykiki.ui.KikiFlow

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("kiki", Context.MODE_PRIVATE)
        setContent {
            val vm: ChatViewModel = viewModel()
            var inChat by remember { mutableStateOf(false) }
            if (inChat) {
                ChatApp(vm)
            } else {
                KikiFlow(prefs = prefs, onDone = { inChat = true })
            }
        }
    }
}
