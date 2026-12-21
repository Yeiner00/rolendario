package io.github.yeiner00.rolendario.ui.screens

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import io.github.yeiner00.rolendario.R
import io.github.yeiner00.rolendario.ui.theme.Spacing

/** Direcciones públicas de la app: las mismas de la ficha de Play y la política de privacidad. */
internal object AboutLinks {
    const val FEEDBACK_EMAIL = "yeiner00@gmail.com"
    const val PRIVACY = "https://yeiner00.github.io/rolendario/privacidad.html"
    const val SOURCE = "https://github.com/Yeiner00/rolendario"
}

/** Un componente de código abierto que la app incluye y la licencia con que se distribuye. */
private data class LicensedPart(@StringRes val name: Int, @StringRes val holder: Int, val license: String)

private val LicensedParts = listOf(
    LicensedPart(R.string.license_part_app, R.string.license_holder_app, "MIT"),
    LicensedPart(R.string.license_part_compose, R.string.license_holder_aosp, "Apache 2.0"),
    LicensedPart(R.string.license_part_room, R.string.license_holder_aosp, "Apache 2.0"),
    LicensedPart(R.string.license_part_kotlin, R.string.license_holder_jetbrains, "Apache 2.0"),
    LicensedPart(R.string.license_part_symbols, R.string.license_holder_google, "Apache 2.0"),
    LicensedPart(R.string.license_part_holidays, R.string.license_holder_holidays, "MIT"),
    LicensedPart(R.string.license_part_inter, R.string.license_holder_inter, "OFL 1.1")
)

/**
 * Más opciones → Acerca de: qué app es y qué versión, cómo escribir, la política de privacidad,
 * el código y las licencias. Las licencias se abren en el mismo diálogo; atrás vuelve.
 */
@Composable
internal fun AboutDialog(onShowIntro: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val version = remember(context) { appVersion(context) }
    var licenses by rememberSaveable { mutableStateOf(false) }
    NoteDialog(
        onDismissRequest = onDismiss,
        title = { if (licenses) Text(stringResource(R.string.about_licenses)) else AboutHeader(version) },
        text = {
            // Dentro del Dialog: su ventana recibe el atrás antes que la actividad.
            BackHandler(enabled = licenses) { licenses = false }
            Column(Modifier.verticalScroll(rememberScrollState()).testTag("about_dialog")
                .semantics { testTagsAsResourceId = true }) {
                if (licenses) LicensesContent(context)
                else AboutContent(context, version, onShowIntro, onOpenLicenses = { licenses = true })
            }
        },
        confirmButton = {
            if (licenses) TextButton(onClick = { licenses = false }, modifier = Modifier.testTag("licenses_back")) { Text(stringResource(R.string.back)) }
            else TextButton(onClick = onDismiss, modifier = Modifier.testTag("about_close")) { Text(stringResource(R.string.close)) }
        },
        dismissButton = {}
    )
}

@Composable
private fun AboutHeader(version: String) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        AppIcon(Modifier.size(72.dp))
        Spacer(Modifier.size(Spacing.m))
        Text("Rolendario", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.about_version, version), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.testTag("about_version"))
        Spacer(Modifier.size(Spacing.s))
        Text(stringResource(R.string.about_tagline), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** El ícono adaptable de la app, recortado como lo muestra el teléfono. */
@Composable
private fun AppIcon(modifier: Modifier) {
    Box(modifier.clip(RoundedCornerShape(22.dp)), contentAlignment = Alignment.Center) {
        // Las capas miden 108 de lado y se ve el centro (72): se dibujan a 1.5× y se recortan.
        Image(painterResource(R.drawable.ic_launcher_background), contentDescription = null, Modifier.requiredSize(108.dp))
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, Modifier.requiredSize(108.dp))
    }
}

@Composable
private fun AboutContent(context: Context, version: String, onShowIntro: () -> Unit, onOpenLicenses: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        AboutRow(R.drawable.symbol_mail, stringResource(R.string.about_feedback), stringResource(R.string.about_feedback_hint), "about_feedback") {
            sendFeedback(context, version)
        }
        AboutRow(R.drawable.symbol_auto_stories, stringResource(R.string.about_intro), stringResource(R.string.about_intro_hint), "about_intro",
            onClick = onShowIntro)
        val privacyUrl = stringResource(R.string.privacy_url)
        AboutRow(R.drawable.symbol_privacy_tip, stringResource(R.string.about_privacy), stringResource(R.string.about_privacy_hint), "about_privacy") {
            openLink(context, privacyUrl)
        }
        AboutRow(R.drawable.symbol_code, stringResource(R.string.about_source), "github.com/Yeiner00/rolendario", "about_source") {
            openLink(context, AboutLinks.SOURCE)
        }
        AboutRow(R.drawable.symbol_description, stringResource(R.string.about_licenses), stringResource(R.string.about_licenses_hint), "about_licenses",
            onClick = onOpenLicenses)
        Spacer(Modifier.size(Spacing.m))
        Text(
            stringResource(R.string.about_footer),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AboutRow(icon: Int, title: String, detail: String, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = Spacing.s, vertical = Spacing.s)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(Spacing.l))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LicensesContent(context: Context) {
    val apache = remember(context) { readAsset(context, "licenses/material-symbols.txt") }
    val mit = remember(context) { readAsset(context, "licenses/rolendario.txt") }
    val holidays = remember(context) { readAsset(context, "licenses/holidays.txt") }
    val inter = remember(context) { readAsset(context, "licenses/inter.txt") }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
        Text(stringResource(R.string.licenses_intro),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                LicensedParts.forEachIndexed { index, part ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column {
                        Text(stringResource(part.name), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("${stringResource(part.holder)} · ${part.license}", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        LicenseText(stringResource(R.string.license_mit), mit, "license_mit")
        LicenseText(stringResource(R.string.license_mit_holidays), holidays, "license_holidays")
        LicenseText(stringResource(R.string.license_apache), apache, "license_apache")
        LicenseText(stringResource(R.string.license_ofl), inter, "license_ofl")
    }
}

@Composable
private fun LicenseText(title: String, text: String, tag: String) {
    Column(Modifier.testTag(tag), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() })
        Text(reflow(text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * Los textos de licencia vienen cortados a 80 columnas: en una pantalla angosta esos saltos
 * parten las líneas a la mitad. Une las líneas de cada párrafo y deja que el texto fluya.
 */
internal fun reflow(text: String): String =
    text.trim().lines().joinToString("\n") { it.trim() }.split(Regex("\n{2,}"))
        .joinToString("\n\n") { paragraph -> paragraph.lines().joinToString(" ") }

internal fun appVersion(context: Context): String =
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"

private fun readAsset(context: Context, path: String): String =
    runCatching { context.assets.open(path).bufferedReader().use { it.readText() } }.getOrDefault("")

/** Abre la app de correo con el destinatario y el asunto; sin ninguna, copia la dirección. */
internal fun sendFeedback(context: Context, version: String) {
    val intent = Intent(Intent.ACTION_SENDTO, "mailto:".toUri())
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(AboutLinks.FEEDBACK_EMAIL))
        .putExtra(Intent.EXTRA_SUBJECT, "Rolendario $version")
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.clip_email_label), AboutLinks.FEEDBACK_EMAIL))
        Toast.makeText(context, context.getString(R.string.no_email_app, AboutLinks.FEEDBACK_EMAIL), Toast.LENGTH_LONG).show()
    }
}

internal fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, context.getString(R.string.no_browser), Toast.LENGTH_LONG).show()
    }
}
