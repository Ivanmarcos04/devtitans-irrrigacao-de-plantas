package com.example.irrigacaointeligente

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.irrigacaointeligente.data.local.AppDatabase
import com.example.irrigacaointeligente.data.local.IrrigationRepository
import com.example.irrigacaointeligente.data.local.entity.TelemetryEntity
import com.example.irrigacaointeligente.ui.theme.IrrigacaoInteligenteTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IrrigacaoInteligenteTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    DatabaseTestScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun DatabaseTestScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val repository = remember {
        IrrigationRepository(AppDatabase.getInstance(context))
    }
    val scope = rememberCoroutineScope()

    // Observa o banco em tempo real via Flow
    val activeProfile by repository.activeProfile.collectAsState(initial = null)
    val latestTelemetry by repository.latestTelemetry.collectAsState(initial = null)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = "Teste do Banco Room - Irrigação")
        Spacer(modifier = Modifier.height(8.dp))

        Text(text = "Perfil Ativo: ${activeProfile?.name ?: "Nenhum"}")
        Text(text = "Solo: ${latestTelemetry?.soilMoisturePercent ?: "--"} %")
        Text(text = "Temperatura: ${latestTelemetry?.airTemperature ?: "--"} °C")
        Text(text = "Umidade do Ar (UR): ${latestTelemetry?.airHumidity ?: "--"} %")
        Text(text = "Vazão: ${latestTelemetry?.currentFlowMlMin ?: "--"} mL/min")

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = {
                scope.launch(Dispatchers.IO) {
                    repository.saveTelemetry(
                        TelemetryEntity(
                            timestamp = System.currentTimeMillis(),
                            soilMoistureRaw = Random.nextInt(1200, 3200),
                            soilMoisturePercent = Random.nextInt(25, 85).toFloat(),
                            airTemperature = Random.nextInt(24, 34).toFloat(),
                            airHumidity = Random.nextInt(50, 85).toFloat(),
                            vpd = 1.15f,
                            currentFlowMlMin = Random.nextInt(0, 120).toFloat()
                        )
                    )
                }
            }
        ) {
            Text(text = "Simular Leitura dos Sensores")
        }
    }
}