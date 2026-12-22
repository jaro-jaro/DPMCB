package cz.jaro.dpmcb.ui.loading

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastRoundToInt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import cz.jaro.dpmcb.data.helperclasses.superNavigateFunction
import cz.jaro.dpmcb.data.helperclasses.timeFlow
import cz.jaro.dpmcb.data.helperclasses.two
import cz.jaro.dpmcb.data.viewModel
import cz.jaro.dpmcb.ui.main.SuperRoute
import cz.jaro.dpmcb.ui.theme.LocalIsDarkThemeUsed
import dpmcb.composeapp.generated.resources.Res
import dpmcb.composeapp.generated.resources.logo_jaro_black
import dpmcb.composeapp.generated.resources.logo_jaro_white
import org.jetbrains.compose.resources.painterResource

@Composable
fun Loading(
    navController: NavHostController,
    args: SuperRoute.Loading,
    reset: suspend () -> Unit,
    viewModel: LoadingViewModel = viewModel<LoadingViewModel>(
        LoadingViewModel.Parameters(
            allowUpdate = args.allowUpdate == true,
            forceUpdate = args.forceUpdate == true,
            link = args.link,
            reset = reset,
        )
    ),
) {
    LaunchedEffect(Unit) {
        viewModel.setNavigate(navController.superNavigateFunction)
    }

    val state by viewModel.state.collectAsStateWithLifecycle()

    LoadingScreen(
        state = state,
        onEvent = viewModel::onEvent,
    )
}

@Composable
fun LoadingScreen(
    state: LoadingState,
    onEvent: (LoadingEvent) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxSize(),
    ) {
        Box(
            Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .fillMaxWidth(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val time by timeFlow.collectAsStateWithLifecycle()
                Text(
                    text = "${time.hour.two()}:${time.minute.two()}:${time.second.two()}",
                    Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = .38F),
                )
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .padding(all = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(
                    if (LocalIsDarkThemeUsed.current) Res.drawable.logo_jaro_black else Res.drawable.logo_jaro_white
                ),
                contentDescription = "Logo JARO",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                colorFilter = ColorFilter.colorMatrix(ColorMatrix())
            )
            when (state) {
                is LoadingState.Loading -> {
                    if (state.progress == null) {
                        Text(state.infoText, textAlign = TextAlign.Center)
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp)
                        )
                    } else {
                        Text("${state.infoText} ${state.progress.times(100).fastRoundToInt()} %", textAlign = TextAlign.Center)
                        val animatedProgress by animateFloatAsState(
                            state.progress,
                            label = "Loading progress",
                            animationSpec = spring(dampingRatio = 2F)
                        )
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        )
                    }
                }

                LoadingState.Error -> {
                    Text("Zdá se, ža vaše jizdní řády uložené v zařízení jsou poškozené!")
                    DownloadButton(onEvent)
                }

                LoadingState.Offline -> {
                    Text("Na stažení jizdních řádů je potřeba připojení k internetu!")
                }
            }
        }
    }
}

@Composable
private fun DownloadButton(onEvent: (LoadingEvent) -> Unit) {
    TextButton(
        onClick = {
            onEvent(LoadingEvent.DownloadDataIfError)
        },
        contentPadding = ButtonDefaults.TextButtonContentPadding,
    ) {
        Icon(Icons.Default.Download, null, Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text("Stáhnout nové JŘ")
    }
}