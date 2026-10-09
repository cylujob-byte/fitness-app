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
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fitnessapp.ui.theme.FitnessTheme

/** Shown from Health Connect's permission screen to explain how the data is used. */
class HealthPermissionsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FitnessTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.safeDrawingPadding().padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("健康資料的用途", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "健身助手會讀取睡眠、心率、步數和飲食紀錄，用來和你自己近兩週的平常值比較，" +
                                "判斷今天的狀態，並在狀態偏差時調降建議重量。",
                        )
                        Text(
                            "完成訓練後，會把這次的重量訓練和估算的活動消耗卡路里寫入健康資料，" +
                                "讓 Samsung Health 等 app 看得到。刪除訓練時會一併移除。",
                        )
                        Text("資料只在這支手機上計算，不會上傳到任何伺服器。")
                        Button(onClick = { finish() }) { Text("知道了") }
                    }
                }
            }
        }
    }
}
