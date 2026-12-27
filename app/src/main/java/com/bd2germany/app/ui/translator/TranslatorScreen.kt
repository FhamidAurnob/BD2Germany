package com.bd2germany.app.ui.translator

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bd2germany.app.data.translate.TargetLanguage
import com.bd2germany.app.ui.components.ScreenScaffold
import com.bd2germany.app.ui.components.TtsHelpCard
import com.bd2germany.app.ui.components.rememberTextToSpeech
import com.bd2germany.app.ui.components.rememberVoiceMissing
import com.bd2germany.app.ui.theme.Danger
import com.bd2germany.app.ui.theme.Ink
import com.bd2germany.app.ui.theme.InkMuted
import com.bd2germany.app.ui.theme.LightPalette
import com.bd2germany.app.ui.theme.Navy
import com.bd2germany.app.ui.theme.OnPrimary
import com.bd2germany.app.ui.theme.Outline
import com.bd2germany.app.ui.theme.Primary
import com.bd2germany.app.ui.theme.Warn
import java.util.Locale

@Composable
fun TranslatorScreen(onBack: () -> Unit, vm: TranslatorViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    // Text-to-speech for reading translations aloud
    val ttsHandle = rememberTextToSpeech()
    val targetLocale = remember(s.target) { Locale.forLanguageTag(s.target.localeTag) }
    val targetVoiceMissing = rememberVoiceMissing(ttsHandle, targetLocale)

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        vm.onSpeechResult(text)
    }
    val startListening = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "de-DE")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Sprechen Sie jetzt… (speak German now)")
        }
        try {
            speechLauncher.launch(intent)
        } catch (e: ActivityNotFoundException) {
            vm.showMessage("Speech recognition isn't available on this phone. Install or enable the Google app.")
        }
    }

    ScreenScaffold(
        title = "Live translator",
        subtitle = "German → English or বাংলা, works offline",
        onBack = onBack,
        headerExtra = { TargetSwitch(s.target, vm::setTarget) },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ModeTabs(s.mode, vm::setMode)

            AnimatedVisibility(s.modelStatus != ModelStatus.Ready, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                ModelBanner(s.modelStatus, s.target, onRetry = vm::prepareModel)
            }

            AnimatedContent(targetState = s.mode, transitionSpec = { fadeIn(tween(250)) togetherWith fadeOut(tween(150)) }, label = "mode") { mode ->
                when (mode) {
                    InputMode.Type -> TypeInput(s.input, vm::onInput, vm::clear)
                    InputMode.Speak -> SpeakInput(s.input, onListen = startListening)
                    InputMode.Camera -> CameraInput(
                        scanning = s.scanning,
                        recognized = s.input,
                        onCaptured = vm::scanBitmap,
                        onPicked = { uri -> vm.scanUri(context, uri) },
                        onFailure = vm::showMessage,
                    )
                }
            }

            s.message?.let { msg ->
                Surface(shape = RoundedCornerShape(8.dp), color = Danger.copy(alpha = 0.08f), modifier = Modifier.fillMaxWidth()) {
                    Text(msg, color = Danger, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                }
            }

            OutputCard(
                target = s.target,
                text = s.output,
                loading = s.translating,
                onCopy = { clipboard.setText(AnnotatedString(s.output)) },
                onSpeak = {
                    val engine = ttsHandle.engine
                    if (engine == null) {
                        vm.showMessage("Text-to-speech isn't ready on this phone. See the voice tip below.")
                    } else {
                        val result = engine.setLanguage(targetLocale)
                        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                            vm.showMessage("Your phone has no ${s.target.name} voice installed. Follow the voice tip below.")
                        } else {
                            engine.speak(s.output, TextToSpeech.QUEUE_FLUSH, null, "bd2g-output")
                        }
                    }
                },
            )

            if (s.output.isNotBlank() || targetVoiceMissing) {
                TtsHelpCard(handle = ttsHandle, languageName = s.target.name, voiceMissing = targetVoiceMissing)
            }
        }
    }
}

@Composable
private fun TargetSwitch(target: TargetLanguage, onChange: (TargetLanguage) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = 0.14f)) {
            Text("Deutsch", color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
        }
        Text("  →  ", color = Color.White, style = MaterialTheme.typography.titleMedium)
        Row(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .padding(3.dp),
        ) {
            TargetLanguage.entries.forEach { t ->
                val selected = t == target
                val bg by animateColorAsState(if (selected) Color.White else Color.Transparent, label = "target-bg")
                val fg by animateColorAsState(if (selected) LightPalette.ink else Color.White, label = "target-fg")
                Text(
                    t.label,
                    color = fg,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(bg)
                        .clickable { onChange(t) }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun ModeTabs(mode: InputMode, onChange: (InputMode) -> Unit) {
    val items = listOf(
        Triple(InputMode.Type, "Type", Icons.Outlined.Keyboard),
        Triple(InputMode.Speak, "Listen", Icons.Outlined.Mic),
        Triple(InputMode.Camera, "Camera", Icons.Outlined.CameraAlt),
    )
    val index = items.indexOfFirst { it.first == mode }
    val position by animateFloatAsState(index.toFloat(), spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow), label = "tab")
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(4.dp),
    ) {
        val third = maxWidth / 3
        Box(
            Modifier
                .offset(x = third * position)
                .width(third)
                .fillMaxHeight()
                .clip(RoundedCornerShape(8.dp))
                .background(Primary),
        )
        Row(Modifier.fillMaxSize()) {
            items.forEach { (m, label, icon) ->
                val selected = m == mode
                val color by animateColorAsState(if (selected) OnPrimary else InkMuted, label = "tab-color")
                Row(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onChange(m) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(label, color = color, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun ModelBanner(status: ModelStatus, target: TargetLanguage, onRetry: () -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = Warn.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Download, contentDescription = null, tint = Warn)
                Spacer(Modifier.width(10.dp))
                Text(
                    when (status) {
                        ModelStatus.Failed -> "Language pack not downloaded"
                        else -> "Preparing German → ${target.name} (one-time download, about 30 MB)"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
            if (status == ModelStatus.Failed) {
                OutlinedButton(onClick = onRetry, shape = RoundedCornerShape(8.dp)) { Text("Try again", color = Ink) }
            } else {
                LinearProgressIndicator(color = Primary, trackColor = Outline, modifier = Modifier.fillMaxWidth().clip(CircleShape))
            }
        }
    }
}

@Composable
private fun TypeInput(text: String, onChange: (String) -> Unit, onClear: () -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, Outline), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 12.dp, top = 6.dp)) {
                Text("DEUTSCH", style = MaterialTheme.typography.labelMedium, color = Primary, modifier = Modifier.weight(1f))
                if (text.isNotEmpty()) {
                    IconButton(onClick = onClear) { Icon(Icons.Outlined.Close, contentDescription = "Clear", tint = InkMuted) }
                }
            }
            TextField(
                value = text,
                onValueChange = onChange,
                placeholder = { Text("Type or paste German text… z.B. \"Wo ist die Bibliothek?\"") },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    cursorColor = Primary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 130.dp),
            )
        }
    }
}

@Composable
private fun SpeakInput(heard: String, onListen: () -> Unit) {
    val loop = rememberInfiniteTransition(label = "mic")
    val pulse by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "mic-pulse")

    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, Outline), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                listOf(0f, 0.5f).forEach { shift ->
                    val p = (pulse + shift) % 1f
                    Box(
                        Modifier
                            .size(150.dp)
                            .scale(0.55f + 0.45f * p)
                            .clip(CircleShape)
                            .background(Primary.copy(alpha = 0.25f * (1f - p))),
                    )
                }
                Box(
                    Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(Primary)
                        .clickable(onClick = onListen),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Mic, contentDescription = "Start listening", tint = OnPrimary, modifier = Modifier.size(38.dp)) }
            }
            Text("Tap and let someone speak German", style = MaterialTheme.typography.titleMedium)
            Text("Lectures, shop staff, the Bürgeramt…", style = MaterialTheme.typography.bodyMedium, color = InkMuted)
            if (heard.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text("HEARD (DEUTSCH)", style = MaterialTheme.typography.labelMedium, color = Primary)
                        Text(heard, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun CameraInput(
    scanning: Boolean,
    recognized: String,
    onCaptured: (android.graphics.Bitmap, Int) -> Unit,
    onPicked: (android.net.Uri) -> Unit,
    onFailure: (String) -> Unit,
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPermission = it }
    val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) onPicked(uri) }
    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(340.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Navy),
            contentAlignment = Alignment.Center,
        ) {
            if (hasPermission) {
                CameraPreview(imageCapture, Modifier.fillMaxSize())
                // Viewfinder frame
                Box(
                    Modifier
                        .fillMaxWidth(0.82f)
                        .height(170.dp)
                        .border(BorderStroke(2.dp, Color.White.copy(alpha = 0.8f)), RoundedCornerShape(12.dp)),
                )
                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RoundIconButton(Icons.Outlined.PhotoLibrary, "Pick from gallery", 48) {
                        pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                    Box(
                        Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .padding(5.dp)
                            .clip(CircleShape)
                            .background(if (scanning) InkMuted else Primary)
                            .clickable(enabled = !scanning) {
                                imageCapture.takePicture(
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: ImageProxy) {
                                            val rotation = image.imageInfo.rotationDegrees
                                            val bitmap = image.toBitmap()
                                            image.close()
                                            onCaptured(bitmap, rotation)
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            onFailure("Couldn't take the photo. Please try again.")
                                        }
                                    },
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (scanning) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
                        else Icon(Icons.Outlined.Translate, contentDescription = "Scan and translate", tint = OnPrimary)
                    }
                    Spacer(Modifier.size(48.dp))
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Point your camera at signs, letters or forms", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }, shape = RoundedCornerShape(8.dp)) {
                        Text("Allow camera", color = Color.White)
                    }
                    OutlinedButton(
                        onClick = { pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        shape = RoundedCornerShape(8.dp),
                    ) { Text("Pick a photo instead", color = Color.White) }
                }
            }
        }
        if (recognized.isNotBlank()) {
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, Outline), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("FOUND TEXT (DEUTSCH)", style = MaterialTheme.typography.labelMedium, color = Primary)
                    Spacer(Modifier.height(4.dp))
                    Text(recognized, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun CameraPreview(imageCapture: ImageCapture, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val providerFuture = remember { ProcessCameraProvider.getInstance(context) }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                providerFuture.addListener({
                    val provider = providerFuture.get()
                    val preview = Preview.Builder().build().also { it.setSurfaceProvider(surfaceProvider) }
                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
                }, ContextCompat.getMainExecutor(ctx))
            }
        },
    )
    DisposableEffect(Unit) {
        onDispose {
            providerFuture.addListener({ providerFuture.get().unbindAll() }, ContextCompat.getMainExecutor(context))
        }
    }
}

@Composable
private fun RoundIconButton(icon: ImageVector, description: String, size: Int, onClick: () -> Unit) {
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.2f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = description, tint = Color.White) }
}

@Composable
private fun OutputCard(target: TargetLanguage, text: String, loading: Boolean, onCopy: () -> Unit, onSpeak: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Primary.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, Primary.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(target.label.uppercase(), style = MaterialTheme.typography.labelMedium, color = Primary, modifier = Modifier.weight(1f))
                if (loading) CircularProgressIndicator(color = Primary, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.height(8.dp))
            AnimatedContent(targetState = text, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, label = "output") { t ->
                Text(
                    if (t.isBlank()) "Your translation appears here" else t,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 20.sp, lineHeight = 28.sp),
                    color = if (t.isBlank()) InkMuted else Ink,
                    modifier = Modifier.heightIn(min = 60.dp),
                )
            }
            if (text.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = onSpeak) { Icon(Icons.AutoMirrored.Outlined.VolumeUp, contentDescription = "Read aloud", tint = Primary) }
                    IconButton(onClick = onCopy) { Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy", tint = Primary) }
                }
            }
        }
    }
}
