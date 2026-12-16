package com.example.irrigacaointeligente

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.irrigacaointeligente.data.mock.MockDataSeeder
import com.example.irrigacaointeligente.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w1280dp-h800dp-land-mdpi")
class PainelTest {
    @get:Rule val painel = createAndroidComposeRule<MainActivity>()
    private val app
        get() = painel.activity.application as IrrigacaoApp

    @Before
    fun carregar() {
        val db = app.database
        runBlocking(Dispatchers.IO) { MockDataSeeder.seedIfEmpty(db) }
        painel.waitUntil(5000) {
            painel
                .onAllNodesWithText("Hortaliças", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun navegar() {
        with(painel) {
            onNodeWithText("Pausar automático").assertIsDisplayed().performClick()
            onNodeWithText("Retomar automático").assertIsDisplayed()
            onNodeWithContentDescription("Gráfico de Solo").performMouseInput {
                enter(center)
                moveTo(centerRight)
            }
            onNodeWithText("Clima").performClick()
            onNodeWithText("7 dias").performClick()
            onNodeWithText("Resumo · 7 dias").assertIsDisplayed()
            onNodeWithText("Irrigação").performClick()
            onNodeWithContentDescription("Gráfico de Meta, Entregue").performTouchInput {
                click(center)
            }
            onNodeWithText("Todas", substring = true).performClick()
            onAllNodesWithText("Manual").onLast().performClick()
            onNodeWithText("Previsões").performClick()
            onNodeWithText("Ajustar meta (mL)").assertIsDisplayed().performClick()
            onNodeWithText("Cancelar").performClick()
            onNodeWithText("Geral").performClick()
            onNodeWithText("Perfis").performClick()
            waitUntil(5000) { onAllNodesWithText("Ativar").fetchSemanticsNodes().size == 2 }
            onAllNodesWithText("Ativar")[0].performClick()
            waitUntil(5000) {
                onAllNodesWithText("Cactos e Suculentas").fetchSemanticsNodes().isNotEmpty()
            }
        }
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land-mdpi")
    fun compacto() {
        painel.onNodeWithText("Perfis").assertIsDisplayed().performClick()
        painel
            .onNodeWithText("Novo perfil")
            .assertIsDisplayed()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        painel.onNodeWithText("Salvar").assertIsNotEnabled()
        painel.onNodeWithText("Cancelar").performClick()
        painel.onNodeWithText("Fechar").performClick()
        painel.onNodeWithText("Pausar automático").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun cadastrarPerfil() {
        with(painel) {
            onNodeWithText("Perfis").performClick()
            onNodeWithText("Novo perfil").performClick()
            onNodeWithText("Nome").performTextInput("Manjericão")
            onNodeWithText("Planta").performTextInput("Erva")
            onNodeWithText("Solo").performTextInput("Humoso")
            onNodeWithText("Início (h)").performTextReplacement("22")
            onNodeWithText("Fim (h)").performTextReplacement("2")
            onNodeWithText("Salvar").assertIsEnabled().performClick()
            waitUntil(5000) { onAllNodesWithText("Manjericão").fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("22:00 - 02:00", substring = true).assertExists()
        }
    }

    @Test
    fun editarPerfilAtualizaPreviaESalvaSemAtivar() {
        with(painel) {
            onNodeWithText("Perfis").performClick()
            waitUntil(5000) { onAllNodesWithText("Editar").fetchSemanticsNodes().size == 3 }
            onAllNodesWithText("Editar")[0].performClick()
            onNodeWithText("Mínima (%)").performTextReplacement("20")
            onNodeWithText("20–35%").assertIsDisplayed()
            onNodeWithText("Salvar").performClick()
            waitUntil(5000) {
                onAllNodesWithText("Novo perfil").fetchSemanticsNodes().isNotEmpty() &&
                    onAllNodesWithText("20–35%").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Fechar").performClick()
            onNodeWithText("Hortaliças", substring = true).assertIsDisplayed()
        }
    }

    @Test
    fun automaticoRespeitaHorario() {
        val db = app.database
        val repo = app.repository
        runBlocking(Dispatchers.IO) {
            val perfil = db.plantProfileDao().getActiveProfile()!!
            repo.saveProfile(perfil.copy(minSoilMoisture = 75f, maxSoilMoisture = 90f))
            val hoje = inicioDoDia(System.currentTimeMillis())
            var hora = 2
            val motor =
                com.example.irrigacaointeligente.service.MotorIrrigacao(db, repo) {
                    hoje + hora * HORA_MS
                }
            val antes = repo.recentIrrigations.first().size
            motor.cicloTelemetria()
            assertEquals(antes, repo.recentIrrigations.first().size)
            hora = 7
            motor.cicloTelemetria()
            val depois = repo.recentIrrigations.first()
            assertEquals(antes + 1, depois.size)
            assertTrue(
                depois.any { it.requestedAt == hoje + 7 * HORA_MS && it.status == "COMPLETED" }
            )
            assertNull(motor.rega.value)
        }
    }

    @Test
    fun metaParadaEDuplicidade() {
        val motor = app.motor
        val db = app.database
        val repo = app.repository
        runBlocking(Dispatchers.IO) {
            val perfil = db.plantProfileDao().getActiveProfile()!!
            val antes = repo.recentIrrigations.first().size
            motor.atualizarMetaIa(perfil.id, 120f)
            val job = launch { motor.acionarIrrigacao(perfil.id) }
            withTimeout(5000) { motor.rega.first { (it?.entregue ?: 0f) > 0f } }
            motor.acionarIrrigacao(perfil.id)
            motor.parar()
            job.join()
            val eventos = repo.recentIrrigations.first()
            assertEquals(antes + 1, eventos.size)
            val evento = eventos.first()
            assertEquals(120f, evento.targetVolumeMl, .01f)
            assertEquals("STOPPED", evento.status)
            assertTrue(evento.deliveredVolumeMl in .01f..119.99f)
            assertFalse(motor.modoAutomatico.value)
            assertNull(motor.rega.value)
            assertEquals(0f, motor.fluxoInstantaneo.value, 0f)
            assertTrue(db.telemetryDao().getLatest()!!.timestamp <= System.currentTimeMillis())
            val outro = repo.allProfiles.first().first { !it.isActive }
            repo.selectActiveProfile(outro.id)
            val segunda = launch { motor.acionarIrrigacao(outro.id) }
            val rega = withTimeout(5000) { motor.rega.first { it != null }!! }
            assertEquals(metaPadraoMl(outro), rega.meta, .01f)
            segunda.cancelAndJoin()
            assertNull(motor.rega.value)
            assertEquals("INTERRUPTED", repo.recentIrrigations.first().first().status)
        }
    }
}
