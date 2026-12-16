package com.example.sabu.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.sabu.data.remote.LocalNetworkAccess
import com.example.sabu.ui.theme.SABUTheme

@Composable
fun LocalNetworkPermissionGate() {
    if (!LocalNetworkAccess.isRequired()) return
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    var granted by remember { mutableStateOf(LocalNetworkAccess.isGranted(context)) }
    var dismissed by rememberSaveable { mutableStateOf(false) }
    var permanentlyDenied by rememberSaveable { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        granted = LocalNetworkAccess.isGranted(context)
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
        granted = isGranted
        if (!isGranted) {
            permanentlyDenied = activity?.shouldShowRequestPermissionRationale(LocalNetworkAccess.PERMISSION) == false
            dismissed = !permanentlyDenied
        }
    }

    if (granted || dismissed) return

    LocalNetworkPermissionDialog(
        permanentlyDenied = permanentlyDenied,
        onAllow = {
            if (permanentlyDenied) {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                )
            } else {
                launcher.launch(LocalNetworkAccess.PERMISSION)
            }
        },
        onLater = { dismissed = true },
    )
}

@Composable
private fun LocalNetworkPermissionDialog(permanentlyDenied: Boolean, onAllow: () -> Unit, onLater: () -> Unit) {
    AlertDialog(
        onDismissRequest = onLater,
        icon = { Icon(SabuIcons.WifiOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text("Izinkan akses jaringan lokal") },
        text = {
            Text(
                if (permanentlyDenied) {
                    "Izin jaringan lokal sedang ditolak. Buka Setelan › Izin › Perangkat di sekitar, " +
                        "lalu pilih Izinkan supaya SABU bisa terhubung ke server."
                } else {
                    "Server SABU berjalan di jaringan lokal (komputer yang sama atau Wi-Fi yang sama). " +
                        "Android perlu izinmu supaya SABU bisa terhubung ke server itu untuk masuk dan memuat bukumu."
                }
            )
        },
        confirmButton = {
            TextButton(onClick = onAllow) {
                Text(if (permanentlyDenied) "Buka Setelan" else "Izinkan", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onLater) { Text("Nanti", fontWeight = FontWeight.SemiBold) }
        },
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(name = "Izin jaringan lokal")
@Composable
private fun LocalNetworkPermissionDialogPreview() = SABUTheme(darkTheme = false) {
    LocalNetworkPermissionDialog(permanentlyDenied = false, onAllow = {}, onLater = {})
}
