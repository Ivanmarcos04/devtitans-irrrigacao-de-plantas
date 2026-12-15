/*
  Estação de campo (ESP32): solo (YL-38/YL-69) + DHT11 + sensor de vazão YF-S401
  Cada sensor roda em sua própria task do FreeRTOS.

  Ligações:
    YL-38  VCC -> 3V3 | GND -> GND | A0 -> GPIO34 | D0 -> GPIO27 (opcional)
    DHT11  VCC -> 3V3 | GND -> GND | DATA -> GPIO4
    VAZAO  (teste)  botão entre GPIO18 e 3V3 (pull-down interno no GPIO18)
    VAZAO  (real)   YF-S401: vermelho -> 5V | preto -> GND | amarelo (sinal) -> divisor 1k/2k -> GPIO18

  Serial Monitor: 115200 baud
  Biblioteca: "DHT sensor library for ESPx" (DHTesp), de beegee_tokyo
*/

#include <DHTesp.h>

// ---------- Pinos ----------
#define DHT_PIN 4
const int PINO_SOLO_AO = 34;
const int PINO_SOLO_DO = 27;
const int PINO_VAZAO   = 18;

// ---------- Modo do sensor de vazão ----------
// true  = testando com BOTÃO ligado ao 3V3 (pull-down interno, cada clique = 1 pulso)
// false = sensor YF-S401 real com divisor de tensão externo
const bool MODO_BOTAO = true;

// ---------- Calibração do solo (ajuste com o seu sensor) ----------
const int VALOR_SECO    = 3200;
const int VALOR_MOLHADO = 1300;

// ---------- Sensor de vazão YF-S401 ----------
// Datasheet: frequência (Hz) = 98 x vazão (L/min)  ->  ~5880 pulsos por litro
const float FATOR_K          = 98.0;
const float PULSOS_POR_LITRO = 5880.0;

// ---------- Intervalos (ms) ----------
const unsigned long INTERVALO_SOLO_MS  = 1000;
const unsigned long INTERVALO_DHT_MS   = 2500;
const unsigned long INTERVALO_VAZAO_MS = 1000;

const int NUM_AMOSTRAS = 10;

DHTesp dht;
SemaphoreHandle_t serialMutex;

// ======================================================
// Sensor de vazão: contagem de pulsos por interrupção
// ======================================================
volatile uint32_t pulsos = 0;
volatile uint32_t ultimoPulsoUs = 0;
uint32_t debounceUs = 0;
portMUX_TYPE mux = portMUX_INITIALIZER_UNLOCKED;

void IRAM_ATTR isrVazao() {
  uint32_t agora = micros();
  if (agora - ultimoPulsoUs >= debounceUs) {
    portENTER_CRITICAL_ISR(&mux);
    pulsos++;
    portEXIT_CRITICAL_ISR(&mux);
    ultimoPulsoUs = agora;
  }
}

void taskVazao(void *pvParameters) {
  uint32_t totalPulsos = 0;
  for (;;) {
    vTaskDelay(pdMS_TO_TICKS(INTERVALO_VAZAO_MS));

    // lê e zera o contador de forma segura
    portENTER_CRITICAL(&mux);
    uint32_t p = pulsos;
    pulsos = 0;
    portEXIT_CRITICAL(&mux);

    totalPulsos += p;

    float segundos = INTERVALO_VAZAO_MS / 1000.0;
    float frequencia = p / segundos;                 // Hz
    float vazaoLmin  = frequencia / FATOR_K;         // L/min
    float totalML    = (totalPulsos / PULSOS_POR_LITRO) * 1000.0;

    xSemaphoreTake(serialMutex, portMAX_DELAY);
    Serial.print("[VAZAO] Pulsos: ");
    Serial.print(p);
    Serial.print(" | Vazao: ");
    Serial.print(vazaoLmin, 2);
    Serial.print(" L/min | Total: ");
    Serial.print(totalML, 1);
    Serial.print(" mL (");
    Serial.print(totalPulsos);
    Serial.println(" pulsos)");
    xSemaphoreGive(serialMutex);
  }
}

// ======================================================
// Sensor de solo
// ======================================================
int lerMediaSolo() {
  long soma = 0;
  for (int i = 0; i < NUM_AMOSTRAS; i++) {
    soma += analogRead(PINO_SOLO_AO);
    vTaskDelay(pdMS_TO_TICKS(10));
  }
  return soma / NUM_AMOSTRAS;
}

void taskSolo(void *pvParameters) {
  for (;;) {
    int bruto = lerMediaSolo();
    int umidade = map(bruto, VALOR_SECO, VALOR_MOLHADO, 0, 100);
    umidade = constrain(umidade, 0, 100);
    bool digitalUmido = (digitalRead(PINO_SOLO_DO) == LOW);

    const char* estado;
    if (umidade < 30)      estado = "SECO";
    else if (umidade < 70) estado = "UMIDADE MEDIA";
    else                   estado = "UMIDO";

    xSemaphoreTake(serialMutex, portMAX_DELAY);
    Serial.print("[SOLO]  Bruto: ");
    Serial.print(bruto);
    Serial.print(" | Umidade do solo: ");
    Serial.print(umidade);
    Serial.print(" % | Estado: ");
    Serial.print(estado);
    Serial.print(" | D0: ");
    Serial.println(digitalUmido ? "UMIDO" : "SECO");
    xSemaphoreGive(serialMutex);

    vTaskDelay(pdMS_TO_TICKS(INTERVALO_SOLO_MS));
  }
}

// ======================================================
// Sensor DHT11
// ======================================================
void taskDHT(void *pvParameters) {
  for (;;) {
    TempAndHumidity data = dht.getTempAndHumidity();

    xSemaphoreTake(serialMutex, portMAX_DELAY);
    if (dht.getStatus() != 0) {
      Serial.print("[DHT11] ERRO DE LEITURA: ");
      Serial.println(dht.getStatusString());
    } else {
      Serial.print("[DHT11] Temperatura: ");
      Serial.print(data.temperature);
      Serial.print(" °C | Umidade do ar: ");
      Serial.print(data.humidity);
      Serial.println(" %");
    }
    xSemaphoreGive(serialMutex);

    vTaskDelay(pdMS_TO_TICKS(INTERVALO_DHT_MS));
  }
}

// ======================================================
void setup() {
  Serial.begin(115200);

  // Solo
  pinMode(PINO_SOLO_DO, INPUT);
  analogReadResolution(12);
  analogSetPinAttenuation(PINO_SOLO_AO, ADC_11db);

  // DHT11
  dht.setup(DHT_PIN, DHTesp::DHT11);

  // Vazão
  if (MODO_BOTAO) {
    pinMode(PINO_VAZAO, INPUT_PULLDOWN); // botão entre GPIO18 e 3V3
    debounceUs = 30000;                 // 30 ms contra o repique do botão
  } else {
    pinMode(PINO_VAZAO, INPUT);         // sensor real com divisor externo
    debounceUs = 100;                   // filtro leve (máx. ~600 Hz no YF-S401)
  }
  attachInterrupt(digitalPinToInterrupt(PINO_VAZAO), isrVazao, RISING);  // conta ao apertar o botão

  serialMutex = xSemaphoreCreateMutex();

  Serial.println();
  Serial.println("==============================================");
  Serial.println("  ESTACAO DE CAMPO: SOLO + DHT11 + VAZAO");
  Serial.println(MODO_BOTAO ? "  Vazao em MODO BOTAO (teste)" : "  Vazao com SENSOR YF-S401");
  Serial.println("==============================================");
  delay(2000);

  xTaskCreatePinnedToCore(taskSolo,  "TaskSolo",  4096, NULL, 1, NULL, 1);
  xTaskCreatePinnedToCore(taskDHT,   "TaskDHT",   4096, NULL, 1, NULL, 0);
  xTaskCreatePinnedToCore(taskVazao, "TaskVazao", 4096, NULL, 1, NULL, 1);
}

void loop() {
  vTaskDelay(pdMS_TO_TICKS(1000));
}
