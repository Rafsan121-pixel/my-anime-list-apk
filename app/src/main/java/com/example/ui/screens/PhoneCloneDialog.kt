package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.CloneImportMode
import com.example.data.TransferSerializer
import com.example.ui.PhoneCloneUiState
import com.example.ui.theme.*
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import java.util.concurrent.Executors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PhoneCloneDialog(
  cloneState: PhoneCloneUiState,
  onPrepareExport: () -> Unit,
  onPayloadScannedOrLoaded: (String) -> Unit,
  onConfirmImport: (CloneImportMode) -> Unit,
  onDismissPendingImport: () -> Unit,
  onClearFeedback: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val clipboardManager = LocalClipboardManager.current
  val scope = rememberCoroutineScope()

  var activeTab by remember { mutableIntStateOf(0) } // 0 = Send, 1 = Receive
  var showLiveScanner by remember { mutableStateOf(false) }
  var showPasteBox by remember { mutableStateOf(false) }
  var pasteInput by remember { mutableStateOf("") }
  var selectedImportMode by remember { mutableStateOf(CloneImportMode.MERGE) }
  var cameraPermissionDenied by remember { mutableStateOf(false) }

  LaunchedEffect(Unit) { onPrepareExport() }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestPermission(),
      onResult = { granted ->
        if (granted) {
          cameraPermissionDenied = false
          showLiveScanner = true
        } else {
          cameraPermissionDenied = true
        }
      },
    )

  val createJsonLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.CreateDocument("application/json"),
      onResult = { uri ->
        val json = cloneState.qrPayloadInfo?.jsonPayload ?: return@rememberLauncherForActivityResult
        if (uri != null) {
          scope.launch {
            val saved =
              withContext(Dispatchers.IO) {
                runCatching {
                  context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                  }
                }
              }
            Toast.makeText(
                context,
                if (saved.isSuccess) "Backup JSON saved" else "Failed to save JSON file",
                Toast.LENGTH_SHORT,
              )
              .show()
          }
        }
      },
    )

  val openJsonLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument(),
      onResult = { uri ->
        if (uri != null) {
          scope.launch {
            val content =
              withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                      it.readText()
                    }
                  }
                  .getOrNull()
              }
            if (!content.isNullOrBlank()) {
              onPayloadScannedOrLoaded(content)
            } else {
              Toast.makeText(context, "Could not read selected file", Toast.LENGTH_SHORT).show()
            }
          }
        }
      },
    )

  val qrPhotoPickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.PickVisualMedia(),
      onResult = { uri ->
        if (uri != null) {
          scope.launch {
            val decodedText =
              withContext(Dispatchers.Default) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                      val bmp = BitmapFactory.decodeStream(input)
                      if (bmp != null) TransferSerializer.decodeQrFromBitmap(bmp) else null
                    }
                  }
                  .getOrNull()
              }
            if (!decodedText.isNullOrBlank()) {
              onPayloadScannedOrLoaded(decodedText)
            } else {
              Toast.makeText(context, "No valid QR code found in image", Toast.LENGTH_SHORT).show()
            }
          }
        }
      },
    )

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(modifier = Modifier.fillMaxSize(), color = VoidBlack) {
      Column(
        modifier =
          Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
      ) {
        // Top Bar
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(ObsidianBg)
              .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
              onClick = {
                if (showLiveScanner) showLiveScanner = false else onDismiss()
              },
              modifier = Modifier.testTag("clone_close_button"),
            ) {
              Icon(Icons.Filled.Close, contentDescription = "Close", tint = FrostWhite)
            }
            Column {
              Text(
                text = "Phone Clone & Backup",
                style = MaterialTheme.typography.titleLarge,
                color = FrostWhite,
              )
              Text(
                text = "QR code + lossless JSON migration",
                style = MaterialTheme.typography.bodySmall,
                color = MutedLavender,
              )
            }
          }
          Icon(
            imageVector = Icons.Filled.QrCode2,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(end = 8.dp).size(26.dp),
          )
        }

        HorizontalDivider(color = PlumBorder.copy(alpha = 0.45f))

        // Mode Tabs (Send / Receive)
        val accent = MaterialTheme.colorScheme.primary
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          listOf(0 to "Send (This Phone)", 1 to "Receive (Scan / Import)").forEach { (idx, label) ->
            val selected = activeTab == idx
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = if (selected) accent.copy(alpha = 0.2f) else PlumSurface,
              border = BorderStroke(1.dp, if (selected) accent else PlumBorder),
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(14.dp))
                  .clickable {
                    activeTab = idx
                    if (idx == 0) showLiveScanner = false
                    onClearFeedback()
                  }
                  .testTag(if (idx == 0) "clone_tab_send" else "clone_tab_receive"),
            ) {
              Box(
                modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelLarge,
                  color = if (selected) accent else MutedLavender,
                  maxLines = 1,
                )
              }
            }
          }
        }

        Column(
          modifier =
            Modifier.weight(1f)
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 16.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          // Feedback Banners
          cloneState.errorMessage?.let { err ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = NeonRose.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, NeonRose.copy(alpha = 0.6f)),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(err, style = MaterialTheme.typography.bodyMedium, color = FrostWhite, modifier = Modifier.weight(1f))
                IconButton(onClick = onClearFeedback) {
                  Icon(Icons.Filled.Close, contentDescription = "Dismiss error", tint = NeonRose)
                }
              }
            }
          }

          cloneState.importSuccessResult?.let { result ->
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = NeonEmerald.copy(alpha = 0.14f),
              border = BorderStroke(1.dp, NeonEmerald.copy(alpha = 0.6f)),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = NeonEmerald)
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Migration Complete!",
                    style = MaterialTheme.typography.titleSmall,
                    color = FrostWhite,
                  )
                  Text(
                    text = "Added ${result.addedCount}, updated ${result.updatedCount} (total ${result.totalEntries} items processed).",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftLavender,
                  )
                }
              }
            }
          }

          // Pending Import Preview & Confirmation Card
          cloneState.pendingImportBundle?.let { bundle ->
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = PlumSurfaceElevated,
              border = BorderStroke(1.5.dp, accent),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Text(
                  text = "Ready to Import Backup",
                  style = MaterialTheme.typography.titleMedium,
                  color = FrostWhite,
                )
                Text(
                  text =
                    "Contains ${bundle.animeCount} Anime Series, ${bundle.movieCount} Movies, ${bundle.seasonCount} Seasons, and ${bundle.criteria.size} Rating Criteria.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = SoftLavender,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  CloneImportMode.entries.forEach { mode ->
                    val selected = selectedImportMode == mode
                    Surface(
                      shape = RoundedCornerShape(12.dp),
                      color = if (selected) accent.copy(alpha = 0.16f) else PlumSurface,
                      border = BorderStroke(1.dp, if (selected) accent else PlumBorder),
                      modifier =
                        Modifier.fillMaxWidth()
                          .clip(RoundedCornerShape(12.dp))
                          .clickable { selectedImportMode = mode },
                    ) {
                      Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        RadioButton(
                          selected = selected,
                          onClick = { selectedImportMode = mode },
                        )
                        Column {
                          Text(mode.title, style = MaterialTheme.typography.titleSmall, color = FrostWhite)
                          Text(mode.description, style = MaterialTheme.typography.bodySmall, color = MutedLavender)
                        }
                      }
                    }
                  }
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.End,
                ) {
                  TextButton(onClick = onDismissPendingImport) {
                    Text("Cancel", color = MutedLavender)
                  }
                  Spacer(Modifier.width(8.dp))
                  Button(
                    onClick = { onConfirmImport(selectedImportMode) },
                    modifier = Modifier.testTag("confirm_clone_import_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack),
                  ) {
                    Text("Import Now", fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }

          if (activeTab == 0) {
            // SEND TAB
            val bundle = cloneState.exportBundleSummary
            val info = cloneState.qrPayloadInfo

            Surface(
              shape = RoundedCornerShape(20.dp),
              color = PlumSurface,
              border = BorderStroke(1.dp, PlumBorder),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                if (bundle != null) {
                  Text(
                    text =
                      "${bundle.animeCount} Anime · ${bundle.movieCount} Movies · ${bundle.seasonCount} Seasons",
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                  )
                }

                if (cloneState.isGenerating) {
                  CircularProgressIndicator(color = accent)
                } else if (info != null && info.fitsInSingleQr && cloneState.qrBitmap != null) {
                  Box(
                    modifier =
                      Modifier.size(250.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White)
                        .border(2.dp, accent, RoundedCornerShape(18.dp))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Image(
                      bitmap = cloneState.qrBitmap.asImageBitmap(),
                      contentDescription = "Phone Clone QR Code",
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                  Text(
                    text = "Scan this QR code from the second phone's Receive tab (${info.qrPayload.length} chars compressed).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedLavender,
                  )
                } else if (info != null) {
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NeonAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, NeonAmber.copy(alpha = 0.55f)),
                  ) {
                    Column(
                      modifier = Modifier.padding(14.dp),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Text(
                        text = "List Too Large for a Single QR Code",
                        style = MaterialTheme.typography.titleSmall,
                        color = NeonAmber,
                      )
                      Text(
                        text =
                          "Your compressed library is ${info.qrPayload.length} characters (limit ${TransferSerializer.MAX_QR_CHAR_LIMIT}). Use JSON File Export or Share below for 100% lossless transfer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftLavender,
                      )
                    }
                  }
                }
              }
            }

            // Companion JSON Export / Share Fallback Buttons
            Surface(
              shape = RoundedCornerShape(18.dp),
              color = PlumSurface,
              border = BorderStroke(1.dp, PlumBorder),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = "JSON File & Text Backup",
                  style = MaterialTheme.typography.titleMedium,
                  color = FrostWhite,
                )
                Text(
                  text = "Includes all anime, linked movies, seasons, Coming Soon metadata, custom rating criteria, and notes.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MutedLavender,
                )
                Button(
                  onClick = { createJsonLauncher.launch("my_anime_list_backup.json") },
                  enabled = info != null,
                  modifier = Modifier.fillMaxWidth().testTag("export_json_file_button"),
                  colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack),
                ) {
                  Icon(Icons.Filled.Download, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text("Save .json Backup File", fontWeight = FontWeight.Bold)
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedButton(
                    onClick = {
                      val payload = info?.jsonPayload ?: return@OutlinedButton
                      clipboardManager.setText(AnnotatedString(payload))
                      Toast.makeText(context, "JSON copied to clipboard", Toast.LENGTH_SHORT).show()
                    },
                    enabled = info != null,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, PlumBorder),
                  ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy JSON")
                  }
                  OutlinedButton(
                    onClick = {
                      val payload = info?.jsonPayload ?: return@OutlinedButton
                      val sendIntent =
                        Intent(Intent.ACTION_SEND).apply {
                          type = "text/plain"
                          putExtra(Intent.EXTRA_SUBJECT, "My Anime List Backup")
                          putExtra(Intent.EXTRA_TEXT, payload)
                        }
                      context.startActivity(Intent.createChooser(sendIntent, "Share Anime List Backup"))
                    },
                    enabled = info != null,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, PlumBorder),
                  ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                  }
                }
              }
            }
          } else {
            // RECEIVE TAB
            if (showLiveScanner) {
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = PlumSurface,
                border = BorderStroke(1.5.dp, accent),
              ) {
                Column(
                  modifier = Modifier.padding(12.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Point Camera at Source Phone QR",
                      style = MaterialTheme.typography.titleSmall,
                      color = FrostWhite,
                    )
                    TextButton(onClick = { showLiveScanner = false }) {
                      Text("Stop", color = NeonRose)
                    }
                  }
                  Box(
                    modifier =
                      Modifier.fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(2.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                  ) {
                    QrCameraScannerPreview(
                      onQrDetected = { code ->
                        showLiveScanner = false
                        onPayloadScannedOrLoaded(code)
                      }
                    )
                  }
                }
              }
            } else {
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = PlumSurface,
                border = BorderStroke(1.dp, PlumBorder),
              ) {
                Column(
                  modifier = Modifier.padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Text(
                    text = "Import From Another Phone",
                    style = MaterialTheme.typography.titleMedium,
                    color = FrostWhite,
                  )
                  Button(
                    onClick = {
                      val granted =
                        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                          PackageManager.PERMISSION_GRANTED
                      if (granted) {
                        cameraPermissionDenied = false
                        showLiveScanner = true
                      } else {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                      }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("scan_qr_camera_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack),
                  ) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Scan QR with Camera", fontWeight = FontWeight.Bold)
                  }

                  if (cameraPermissionDenied) {
                    Text(
                      text = "Camera permission was denied. You can still scan a QR screenshot or import a .json file below.",
                      style = MaterialTheme.typography.bodySmall,
                      color = NeonAmber,
                    )
                  }

                  OutlinedButton(
                    onClick = {
                      qrPhotoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                      )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, PlumBorder),
                  ) {
                    Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Scan QR From Gallery Image")
                  }

                  OutlinedButton(
                    onClick = { openJsonLauncher.launch(arrayOf("application/json", "text/*", "*/*")) },
                    modifier = Modifier.fillMaxWidth().testTag("import_json_file_button"),
                    border = BorderStroke(1.dp, accent),
                  ) {
                    Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Import .json Backup File")
                  }

                  TextButton(
                    onClick = { showPasteBox = !showPasteBox },
                    modifier = Modifier.align(Alignment.Start),
                  ) {
                    Text(
                      if (showPasteBox) "Hide Paste Box" else "Paste Transfer Code / JSON",
                      color = SoftLavender,
                    )
                  }

                  if (showPasteBox) {
                    OutlinedTextField(
                      value = pasteInput,
                      onValueChange = { pasteInput = it },
                      label = { Text("Paste MALZ1:... or JSON here") },
                      minLines = 3,
                      maxLines = 6,
                      modifier = Modifier.fillMaxWidth(),
                      colors = darkTextFieldColors(),
                    )
                    Button(
                      onClick = { onPayloadScannedOrLoaded(pasteInput) },
                      enabled = pasteInput.isNotBlank(),
                      modifier = Modifier.align(Alignment.End),
                      colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = VoidBlack),
                    ) {
                      Text("Parse Transfer Data", fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            }
          }

          Spacer(Modifier.height(20.dp))
        }
      }
    }
  }
}

@Composable
private fun QrCameraScannerPreview(onQrDetected: (String) -> Unit) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
  val previewView = remember { PreviewView(context) }
  var hasEmitted by remember { mutableStateOf(false) }

  DisposableEffect(lifecycleOwner) {
    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
    val mainExecutor = ContextCompat.getMainExecutor(context)

    cameraProviderFuture.addListener(
      {
        runCatching {
          val cameraProvider = cameraProviderFuture.get()
          val preview =
            Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
          val analysis =
            ImageAnalysis.Builder()
              .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
              .build()
              .also { imageAnalysis ->
                imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                  if (!hasEmitted) {
                    val decoded = decodeQrFromImageProxy(imageProxy)
                    if (!decoded.isNullOrBlank()) {
                      hasEmitted = true
                      mainExecutor.execute { onQrDetected(decoded) }
                    }
                  }
                  imageProxy.close()
                }
              }

          cameraProvider.unbindAll()
          cameraProvider.bindToLifecycle(
            lifecycleOwner,
            CameraSelector.DEFAULT_BACK_CAMERA,
            preview,
            analysis,
          )
        }
      },
      mainExecutor,
    )

    onDispose {
      runCatching { cameraProviderFuture.get().unbindAll() }
      cameraExecutor.shutdown()
    }
  }

  AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
}

private fun decodeQrFromImageProxy(image: ImageProxy): String? {
  if (image.format != ImageFormat.YUV_420_888 &&
    image.format != ImageFormat.YUV_422_888 &&
    image.format != ImageFormat.YUV_444_888
  ) {
    return null
  }
  return runCatching {
      val yBuffer = image.planes[0].buffer
      val ySize = yBuffer.remaining()
      val data = ByteArray(ySize)
      yBuffer.get(data, 0, ySize)
      val source =
        PlanarYUVLuminanceSource(
          data,
          image.width,
          image.height,
          0,
          0,
          image.width,
          image.height,
          false,
        )
      val bitmap = BinaryBitmap(HybridBinarizer(source))
      val hints = mapOf(DecodeHintType.TRY_HARDER to true)
      QRCodeReader().decode(bitmap, hints).text
    }
    .getOrNull()
}
