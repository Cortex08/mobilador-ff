package com.mobilador.ff.presentation.screens.testmapping

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mobilador.ff.R
import com.mobilador.ff.presentation.components.MobiladorTopBar
import kotlin.random.Random

/**
 * Tela "Testar mapeamento" (antes um app `:demo` separado — Seção 11, etapa 7
 * do assistente). Não tem nenhuma lógica própria de mapeamento: serve apenas
 * para o usuário sentir, em segurança, o efeito do serviço de acessibilidade
 * do Mobilador FF. Ative o mapeamento (ou deixe a ativação automática entrar
 * em ação ao abrir o Free Fire) e tente "acertar" os alvos abaixo usando o
 * teclado/mouse configurado — os toques chegam aqui como em qualquer outro app.
 */
@Composable
fun TestMappingScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = { MobiladorTopBar(title = stringResource(R.string.test_mapping_title), onBack = onBack) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(0xFF0E1A12)),
        ) {
            TargetTrainingArena()
        }
    }
}

private data class Target(val id: Int, val offset: Offset, val radius: Float)

/**
 * Núcleo reutilizável da arena de alvos: usado tanto pela [TestMappingScreen]
 * quanto embutido no passo 7 do assistente inicial (ver `WizardScreen`).
 */
@Composable
fun TargetTrainingArena(modifier: Modifier = Modifier, showHelp: Boolean = true) {
    var score by remember { mutableStateOf(0) }
    var helpVisible by remember { mutableStateOf(showHelp) }
    var nextId by remember { mutableStateOf(0) }
    var targets by remember {
        mutableStateOf(List(5) { randomTarget(nextId++) })
    }

    fun hit(id: Int) {
        score += 1
        targets = targets.map { if (it.id == id) randomTarget(nextId++) else it }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Fundo quadriculado simples, só para dar noção de profundidade da "arena".
            val step = 48f
            var x = 0f
            while (x < size.width) {
                drawLine(Color(0x1AFFFFFF), Offset(x, 0f), Offset(x, size.height))
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(Color(0x1AFFFFFF), Offset(0f, y), Offset(size.width, y))
                y += step
            }
        }

        targets.forEach { target ->
            TargetDot(
                xFraction = target.offset.x,
                yFraction = target.offset.y,
                onHit = { hit(target.id) },
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(color = Color(0x990E1A12), shape = CircleShape) {
                Text(
                    text = stringResource(R.string.test_mapping_score, score),
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        if (helpVisible) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(20.dp),
            ) {
                Surface(color = Color(0xCC0E1A12), shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.test_mapping_help_title),
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.test_mapping_help_body),
                            color = Color(0xFFCCCCCC),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { helpVisible = false },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7C3AED)),
                        ) {
                            Text(stringResource(R.string.test_mapping_help_dismiss))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TargetDot(xFraction: Float, yFraction: Float, onHit: () -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val x = maxWidth * xFraction
        val y = maxHeight * yFraction
        Box(
            modifier = Modifier
                .padding(start = x, top = y)
                .size(56.dp)
                .background(Color(0xFFE53935), CircleShape)
                .clickable(onClick = onHit),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .background(Color(0xFFFFCDD2), CircleShape),
            )
        }
    }
}

private fun randomTarget(id: Int): Target {
    // Mantém os alvos dentro de uma margem segura (0.1..0.85 da tela).
    val x = 0.1f + Random.nextFloat() * 0.75f
    val y = 0.15f + Random.nextFloat() * 0.6f
    return Target(id = id, offset = Offset(x, y), radius = 28f)
}
