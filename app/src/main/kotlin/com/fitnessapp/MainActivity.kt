package com.fitnessapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fitnessapp.ui.navigation.FitnessNavHost
import com.fitnessapp.ui.theme.FitnessTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val databaseTooNew = (application as FitnessApplication).databaseTooNew
        setContent {
            FitnessTheme {
                if (databaseTooNew) DatabaseTooNewScreen() else FitnessNavHost()
            }
        }
    }
}

/** Shown instead of the app when an older build was installed over newer data. */
@Composable
private fun DatabaseTooNewScreen() {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("這個版本太舊，無法開啟你的資料", style = MaterialTheme.typography.headlineSmall)
            Text("手機上的訓練紀錄是由比較新的版本建立的。請重新安裝最新版的 App，紀錄都還在。")
            Text("請不要清除 App 資料或解除安裝，那樣紀錄才會真的消失。", color = MaterialTheme.colorScheme.error)
        }
    }
}
