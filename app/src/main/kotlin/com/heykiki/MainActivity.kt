package com.heykiki

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.heykiki.routines.Routines
import com.heykiki.ui.ChatApp
import com.heykiki.ui.ChatViewModel
import com.heykiki.ui.KikiFlow

class MainActivity : ComponentActivity() {
    private val vm: ChatViewModel by viewModels()
    private var inChat by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("kiki", Context.MODE_PRIVATE)
        handleRoutine(intent)
        setContent {
            if (inChat) {
                ChatApp(vm)
            } else {
                KikiFlow(prefs = prefs, onDone = { inChat = true })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleRoutine(intent)
    }

    /** A routine opened the app: go straight to chat and start the task. */
    private fun handleRoutine(intent: Intent?) {
        val task = intent?.getStringExtra(Routines.EXTRA_RUN) ?: return
        intent.removeExtra(Routines.EXTRA_RUN)
        inChat = true
        vm.sendTask(task, fromRoutine = true)
    }
}
