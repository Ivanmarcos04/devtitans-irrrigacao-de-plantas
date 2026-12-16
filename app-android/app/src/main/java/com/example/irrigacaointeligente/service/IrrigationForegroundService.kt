package com.example.irrigacaointeligente.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.irrigacaointeligente.IrrigacaoApp
import com.example.irrigacaointeligente.R
import kotlinx.coroutines.*

class IrrigationForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        iniciarNotificacaoForeground()
        val app = application as IrrigacaoApp
        serviceScope.launch {
            app.motor.iniciarLoop()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onTimeout(startId: Int, fgsType: Int) {
        (application as IrrigacaoApp).motor.parar()
        stopSelf()
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun iniciarNotificacaoForeground() {
        val channelId = "irrigation_service_24_7"
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                channelId,
                "Simulador de irrigação",
                NotificationManager.IMPORTANCE_LOW,
            )
            manager.createNotificationChannel(canal)
        }
        val notificacao: Notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Irrigação • Simulação")
            .setContentText("Monitorando solo, clima e vazão simulados")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(1, notificacao, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(1, notificacao)
        }
    }

    companion object {
        fun iniciar(context: Context) {
            val intent = Intent(context, IrrigationForegroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
