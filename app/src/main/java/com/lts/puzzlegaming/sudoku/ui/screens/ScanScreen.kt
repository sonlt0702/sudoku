package com.lts.puzzlegaming.sudoku.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lts.puzzlegaming.sudoku.util.Dictionary
import com.lts.puzzlegaming.sudoku.util.PuzzleScanner
import com.lts.puzzlegaming.sudoku.util.ScanResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

private const val FRAME_RATIO = 0.86f // Cạnh khung căn chỉnh / cạnh ngắn của vùng xem
private const val CAPTURE_TIMEOUT_MS = 10_000L

// Khung vuông căn chỉnh ở giữa vùng xem
private fun frameRect(size: IntSize): Rect {
    val side = min(size.width, size.height) * FRAME_RATIO
    val left = (size.width - side) / 2
    val top = (size.height - side) / 2
    return Rect(left, top, left + side, top + side)
}

/**
 * Quét đề: camera có khung căn chỉnh, hoặc chọn ảnh từ thư viện rồi kéo / phóng to cho vừa khung.
 * Ảnh bàn cờ được nhận diện ngay trên máy, kết quả (81 số, 0 = trống) trả về qua onResult.
 */
@Composable
fun ScanScreen(dict: Dictionary, onResult: (ScanResult) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var picked by remember { mutableStateOf<Bitmap?>(null) } // Ảnh từ thư viện đang căn chỉnh
    var working by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var hasCamera by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var permissionAsked by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasCamera = it
        permissionAsked = true
    }
    LaunchedEffect(Unit) {
        if (!hasCamera) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            error = null
            picked = PuzzleScanner.loadBitmap(context, uri)
            if (picked == null) error = dict.scanLoadFailed
        }
    }

    // Nhận diện ảnh bàn cờ đã cắt vuông
    fun recognize(board: Bitmap) {
        working = true
        error = null
        scope.launch {
            val result = runCatching { PuzzleScanner.recognize(board) }
                .onFailure { android.util.Log.e("PuzzleScanner", "Quét đề thất bại", it) }
                .getOrNull()
            working = false
            when {
                result == null -> error = dict.scanFailed
                result.digits.count { it != 0 } == 0 -> error = dict.scanNothing
                else -> onResult(result)
            }
        }
    }

    BackHandler {
        if (picked != null) picked = null else onClose()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            // Thanh trên
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CircleButton("✕") { if (picked != null) picked = null else onClose() }
                Spacer(Modifier.width(12.dp))
                Text(dict.scanTitle, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Black)
            }
            Text(
                if (picked != null) dict.scanCropHint else dict.scanCameraHint,
                color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
            )
            Spacer(Modifier.height(10.dp))

            // Vùng xem: camera hoặc ảnh đang căn chỉnh
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val bmp = picked
                when {
                    bmp != null -> CropView(bmp, dict) { recognize(it) }
                    hasCamera -> CameraView(
                        dict,
                        busy = capturing || working,
                        onCaptureStart = {
                            capturing = true
                            error = null
                            // Một số máy / máy ảo không trả ảnh → không để màn hình chờ mãi
                            scope.launch {
                                delay(CAPTURE_TIMEOUT_MS)
                                if (capturing) {
                                    capturing = false
                                    error = dict.scanCameraTimeout
                                }
                            }
                        },
                        onCaptured = {
                            if (capturing) {
                                capturing = false
                                recognize(it)
                            }
                        },
                        onError = {
                            capturing = false
                            error = dict.scanFailed
                        }
                    )
                    else -> Column(
                        Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("📷", fontSize = 48.sp)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (permissionAsked) dict.scanNoCamera else dict.scanAskingCamera,
                            color = Color.White.copy(alpha = 0.8f), fontSize = 15.sp, textAlign = TextAlign.Center
                        )
                    }
                }
            }

            error?.let {
                Text(
                    it, color = Color(0xFFFF8A80), fontSize = 14.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)
                )
            }

            // Nút chọn ảnh từ thư viện (luôn có, kể cả khi không có quyền camera)
            if (picked == null) {
                OutlinedButton(
                    onClick = { galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).height(48.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("🖼  ${dict.scanFromGallery}", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (working || capturing) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = Color.White)
                    Spacer(Modifier.height(12.dp))
                    Text(if (capturing) dict.scanCapturing else dict.scanWorking, color = Color.White, fontSize = 15.sp)
                }
            }
        }
    }
}

// Camera + khung căn chỉnh + nút chụp. Ảnh chụp được cắt đúng phần nằm trong khung.
@Composable
private fun CameraView(
    dict: Dictionary,
    busy: Boolean,
    onCaptureStart: () -> Unit,
    onCaptured: (Bitmap) -> Unit,
    onError: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    @Suppress("DEPRECATION")
    val imageCapture = remember {
        ImageCapture.Builder()
            .setTargetAspectRatio(AspectRatio.RATIO_4_3)
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    val previewView = remember {
        PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
    }

    DisposableEffect(lifecycleOwner) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val provider = future.get()
            @Suppress("DEPRECATION")
            val preview = Preview.Builder().setTargetAspectRatio(AspectRatio.RATIO_4_3).build()
                .also { it.setSurfaceProvider(previewView.surfaceProvider) }
            runCatching {
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
            }.onFailure { onError() }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            runCatching { ProcessCameraProvider.getInstance(context).get().unbindAll() }
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize().onSizeChanged { viewSize = it }
        )
        FrameOverlay()
        // Nút chụp
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
                .size(74.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.25f))
                .border(4.dp, Color.White, CircleShape)
                .clickable(enabled = !busy) {
                    onCaptureStart()
                    imageCapture.takePicture(
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                val bmp = PuzzleScanner.rotate(image.toBitmap(), image.imageInfo.rotationDegrees)
                                image.close()
                                onCaptured(cropToFrame(bmp, viewSize))
                            }

                            override fun onError(exception: ImageCaptureException) = onError()
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(56.dp).clip(CircleShape).background(Color.White))
        }
        Text(
            dict.scanCapture, color = Color.White, fontSize = 12.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
        )
    }
}

// Ánh xạ khung căn chỉnh (tọa độ màn hình) sang ảnh chụp, theo cách PreviewView FILL_CENTER hiển thị ảnh
private fun cropToFrame(bmp: Bitmap, view: IntSize): Bitmap {
    if (view.width == 0 || view.height == 0) return bmp
    val frame = frameRect(view)
    val scale = max(view.width.toFloat() / bmp.width, view.height.toFloat() / bmp.height)
    val offX = (view.width - bmp.width * scale) / 2
    val offY = (view.height - bmp.height * scale) / 2
    return PuzzleScanner.crop(
        bmp,
        RectF((frame.left - offX) / scale, (frame.top - offY) / scale, (frame.right - offX) / scale, (frame.bottom - offY) / scale)
    )
}

// Ảnh từ thư viện: kéo / chụm để phóng to cho bàn cờ khớp khung, rồi bấm Quét
@Composable
private fun CropView(bmp: Bitmap, dict: Dictionary, onScan: (Bitmap) -> Unit) {
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember(bmp) { mutableFloatStateOf(1f) }
    var pan by remember(bmp) { mutableStateOf(Offset.Zero) }
    val transform = rememberTransformableState { z, p, _ ->
        zoom = (zoom * z).coerceIn(1f, 8f)
        pan += p
    }
    val image = remember(bmp) { bmp.asImageBitmap() }

    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { viewSize = it }
                .transformable(transform)
        ) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = pan.x
                    translationY = pan.y
                }
            )
            FrameOverlay()
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { zoom = 1f; pan = Offset.Zero },
                modifier = Modifier.height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(dict.scanReset, color = Color.White)
            }
            Button(
                onClick = { onScan(cropFromView(bmp, viewSize, zoom, pan)) },
                modifier = Modifier.weight(1f).height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("🔍  ${dict.scanDo}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

/**
 * Đổi khung căn chỉnh từ tọa độ màn hình sang pixel ảnh. Ảnh được vẽ kiểu Fit rồi biến đổi
 * (phóng quanh tâm + dịch): màn hình = tâm + zoom·(q − tâm) + pan, với q là điểm trên ảnh Fit.
 */
private fun cropFromView(bmp: Bitmap, view: IntSize, zoom: Float, pan: Offset): Bitmap {
    if (view.width == 0 || view.height == 0) return bmp
    val fit = min(view.width.toFloat() / bmp.width, view.height.toFloat() / bmp.height)
    val baseX = (view.width - bmp.width * fit) / 2
    val baseY = (view.height - bmp.height * fit) / 2
    val c = Offset(view.width / 2f, view.height / 2f)
    fun toImage(p: Offset): Offset {
        val q = c + (p - c - pan) / zoom
        return Offset((q.x - baseX) / fit, (q.y - baseY) / fit)
    }
    val frame = frameRect(view)
    val tl = toImage(frame.topLeft)
    val br = toImage(frame.bottomRight)
    return PuzzleScanner.crop(bmp, RectF(tl.x, tl.y, br.x, br.y))
}

// Lớp phủ: làm tối ngoài khung, viền khung + lưới 9x9 mờ để căn
@Composable
private fun FrameOverlay() {
    Canvas(Modifier.fillMaxSize()) {
        val frame = frameRect(IntSize(size.width.toInt(), size.height.toInt()))
        clipRect(frame.left, frame.top, frame.right, frame.bottom, clipOp = ClipOp.Difference) {
            drawRect(Color.Black.copy(alpha = 0.55f))
        }
        val step = frame.width / 9
        for (k in 1 until 9) {
            val a = if (k % 3 == 0) 0.55f else 0.2f
            val w = if (k % 3 == 0) 2.dp.toPx() else 1.dp.toPx()
            drawLine(Color.White.copy(alpha = a), Offset(frame.left + k * step, frame.top), Offset(frame.left + k * step, frame.bottom), w)
            drawLine(Color.White.copy(alpha = a), Offset(frame.left, frame.top + k * step), Offset(frame.right, frame.top + k * step), w)
        }
        drawRect(
            Color(0xFF69F0AE), topLeft = frame.topLeft, size = Size(frame.width, frame.height),
            style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx())
        )
    }
}

@Composable
private fun CircleButton(icon: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.15f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(icon, color = Color.White, fontSize = 18.sp)
    }
}
