package com.aistudio.seamlessshare.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.aistudio.seamlessshare.network.DiscoveryDevice
import com.aistudio.seamlessshare.ui.theme.LocalIsDarkTheme
import com.aistudio.seamlessshare.ui.theme.LocalMonoFontFamily
import com.aistudio.seamlessshare.viewmodel.ActiveTransferState
import kotlin.math.cos
import kotlin.math.sin

// Composants de la direction « Signal », communs au desktop, à Android et à l'iPhone.

/**
 * Couleurs d'interrupteur lisibles : à l'arrêt, la bordure et la pastille prennent
 * onSurfaceVariant au lieu d'outline, trop pâle pour être vue (3:1 minimum).
 */
@Composable
fun readableSwitchColors() = SwitchDefaults.colors(
    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
    uncheckedBorderColor = MaterialTheme.colorScheme.onSurfaceVariant
)

/** Icône selon le type d'appareil annoncé lors de la découverte. */
fun deviceIcon(platform: String?): androidx.compose.ui.graphics.vector.ImageVector = when (platform) {
    "android", "ios" -> Icons.Outlined.Smartphone
    "desktop" -> Icons.Outlined.Computer
    else -> Icons.Outlined.Devices
}

/** Couleurs d'un élément mis en avant : le vert du logo plein, en sombre comme en clair. */
@Composable
fun selectedDeviceColors(): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    return if (LocalIsDarkTheme.current) scheme.primary to scheme.onPrimary
    else scheme.primaryContainer to scheme.onPrimaryContainer
}

/** Pastille ronde d'un appareil : son initiale quand il est choisi, sinon l'icône de son type. */
@Composable
fun DeviceAvatar(device: DiscoveryDevice?, selected: Boolean, size: Dp) {
    val (fill, onFill) = selectedDeviceColors()
    val ring = MaterialTheme.colorScheme.background
    Box(
        Modifier
            .size(size + if (selected) 14.dp else 0.dp)
            .then(if (selected) Modifier.border(2.dp, fill, CircleShape).padding(5.dp).border(2.dp, ring, CircleShape) else Modifier)
            .clip(CircleShape)
            .background(if (selected) fill else MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(1.dp, if (selected) fill else MaterialTheme.colorScheme.outlineVariant, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (selected && device != null) {
            Text(
                device.name.trim().firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = onFill
            )
        } else {
            Icon(
                if (device == null) Icons.Outlined.Person else deviceIcon(device.platform),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(size * 0.42f)
            )
        }
    }
}

/**
 * « Radar » des appareils à proximité : vous au centre, les appareils autour, cliquables.
 * Jusqu'à [maxOnRadar] appareils sur le radar ; au-delà, un bouton ouvre la liste complète.
 */
@Composable
fun DeviceRadar(
    devices: List<DiscoveryDevice>,
    selectedName: String?,
    isSearching: Boolean,
    onSelect: (DiscoveryDevice) -> Unit,
    modifier: Modifier = Modifier,
    centerLabel: String = "Vous",
    avatarSize: Dp = 60.dp,
    maxOnRadar: Int = 5,
    emptyHint: String = "Ouvrez Seamless Share sur l'autre appareil, connecté au même Wi-Fi, ou utilisez le QR code.",
    emptyAction: (@Composable () -> Unit)? = null
) {
    var showAll by remember { mutableStateOf(false) }
    val ringColor = MaterialTheme.colorScheme.outlineVariant
    val pulseColor = MaterialTheme.colorScheme.primary
    val transition = rememberInfiniteTransition()
    // Une onde lente part du centre tant que la recherche tourne.
    val pulse by transition.animateFloat(0f, 1f, infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart))

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BoxWithConstraints(
            Modifier.fillMaxWidth().weight(1f, fill = true).clip(MaterialTheme.shapes.large)
                .background(if (LocalIsDarkTheme.current) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.surfaceContainerLowest)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
        ) {
            val w = maxWidth
            val h = maxHeight
            Canvas(Modifier.matchParentSize()) {
                val c = center
                val base = minOf(size.width, size.height)
                listOf(0.26f, 0.5f, 0.76f).forEach { f ->
                    drawCircle(ringColor, radius = base * f, center = c, style = Stroke(1.dp.toPx()))
                }
                if (isSearching) {
                    drawCircle(pulseColor, radius = base * (0.12f + 0.66f * pulse), center = c, alpha = 0.35f * (1f - pulse), style = Stroke(2.dp.toPx()))
                }
            }

            Column(
                Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DeviceAvatar(null, selected = false, size = avatarSize - 8.dp)
                Text(centerLabel, style = MaterialTheme.typography.labelMedium)
            }

            val shown = devices.take(if (devices.size > maxOnRadar) maxOnRadar - 1 else maxOnRadar)
            // Emplacements aux quatre coins (haut gauche, haut droite, bas gauche, bas droite), puis en haut.
            // Deux appareils d'un même côté sont assez écartés pour que leurs noms ne se chevauchent pas.
            val angles = listOf(-145.0, -35.0, 145.0, 35.0, -90.0)
            val itemW = 136.dp
            val itemH = avatarSize + 66.dp
            Box(Modifier.matchParentSize().selectableGroup()) {
                shown.forEachIndexed { i, device ->
                    val a = angles[i % angles.size] * kotlin.math.PI / 180.0
                    val rx = (w - itemW) / 2
                    val ry = (h - itemH) / 2
                    val cx = w / 2 + rx * cos(a).toFloat()
                    val cy = h / 2 + ry * sin(a).toFloat()
                    val x = (cx - itemW / 2).coerceIn(0.dp, (w - itemW).coerceAtLeast(0.dp))
                    val y = (cy - itemH / 2).coerceIn(0.dp, (h - itemH).coerceAtLeast(0.dp))
                    val selected = device.name == selectedName
                    Column(
                        Modifier
                            .offset { IntOffset(x.roundToPx(), y.roundToPx()) }
                            .width(itemW)
                            .focusRing(24.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(device) })
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DeviceAvatar(device, selected, avatarSize)
                        Text(
                            device.name,
                            style = MaterialTheme.typography.titleSmall,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (selected) "Sélectionné" else platformLabel(device.platform),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            if (devices.isEmpty()) {
                Column(
                    Modifier.align(Alignment.BottomCenter).padding(16.dp).widthIn(max = 420.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        if (isSearching) "Recherche des appareils à proximité…" else "Aucun appareil à proximité",
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center
                    )
                    Text(emptyHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    if (emptyAction != null) {
                        Spacer(Modifier.height(6.dp))
                        emptyAction()
                    }
                }
            }
        }

        if (devices.size > maxOnRadar) {
            TextButton(onClick = { showAll = !showAll }, modifier = Modifier.focusRing()) {
                Text(if (showAll) "Masquer la liste" else "Tous les appareils (${devices.size})")
            }
            if (showAll) {
                Column(Modifier.selectableGroup()) {
                    devices.forEach { device ->
                        val selected = device.name == selectedName
                        Row(
                            Modifier.fillMaxWidth().focusRing(14.dp).clip(MaterialTheme.shapes.small)
                                .selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(device) })
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DeviceAvatar(device, selected, 36.dp)
                            Column(Modifier.weight(1f)) {
                                Text(device.name, style = MaterialTheme.typography.titleSmall)
                                Text(platformLabel(device.platform), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Titre d'écran « Signal » : grand, serré, avec une ligne d'état en dessous et des actions à droite. */
@Composable
fun ScreenTitle(
    title: String,
    status: String? = null,
    statusDot: Boolean = false,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.displayMedium,
    /** Largeur en dessous de laquelle les actions passent sous le titre (0 = jamais). */
    wrapWidth: Dp = 720.dp,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
    val heading = @Composable {
        Text(title, style = style, modifier = Modifier.semantics { heading() })
        if (status != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (statusDot) Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    BoxWithConstraints(modifier) {
        // Fenêtre étroite ou grand texte : les actions passent sous le titre au lieu de l'écraser.
        if (maxWidth < wrapWidth * fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                heading()
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
            }
        } else {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { heading() }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
            }
        }
    }
}

/** Texte en Geist Mono (codes, adresses, vitesses). */
@Composable
fun MonoText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = Color.Unspecified,
    maxLines: Int = Int.MAX_VALUE
) {
    Text(
        text, modifier = modifier, style = style.copy(fontFamily = LocalMonoFontFamily.current), color = color,
        maxLines = maxLines, overflow = TextOverflow.Ellipsis
    )
}

/** Code de vérification en très grand, groupé par trois chiffres. */
@Composable
fun VerificationCode(code: String?, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.displayMedium) {
    MonoText(
        formatVerificationCode(code),
        modifier = modifier,
        style = style.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.04.em),
        color = MaterialTheme.colorScheme.primary
    )
}

/** Anneau de progression ; sans valeur, un arc tourne (connexion, compression). */
@Composable
fun ProgressRing(
    progress: Float?,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 4.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val spinTransition = rememberInfiniteTransition()
    val spin by spinTransition.animateFloat(0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing)))
    val animated by animateFloatAsState(progress ?: 0f, tween(300))
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val w = strokeWidth.toPx()
            val arcSize = Size(size.width - w, size.height - w)
            val topLeft = Offset(w / 2, w / 2)
            drawArc(trackColor, 0f, 360f, false, topLeft, arcSize, style = Stroke(w))
            if (progress == null) {
                drawArc(color, spin - 90f, 90f, false, topLeft, arcSize, style = Stroke(w, cap = StrokeCap.Round))
            } else if (animated > 0f) {
                drawArc(color, -90f, 360f * animated.coerceIn(0f, 1f), false, topLeft, arcSize, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

private val IN_PROGRESS = setOf("CONNECTING", "ZIPPING", "AWAITING_REMOTE_APPROVAL", "TRANSFERRING")

/** Le transfert est-il en cours (ni en attente d'une décision locale, ni terminé) ? */
fun isTransferInProgress(status: String) = status in IN_PROGRESS

private fun isTextTransfer(state: ActiveTransferState) = state.fileName == "(texte)" || state.fileName == "(presse-papiers)"

/** Titre court d'un transfert, pour la pastille. */
fun transferHeadline(state: ActiveTransferState): String = when {
    state.status == "COMPLETED" && isTextTransfer(state) && state.direction == "RECEIVE" -> "Texte reçu et copié"
    state.status == "COMPLETED" && isTextTransfer(state) -> "Texte envoyé"
    state.status == "TRANSFERRING" && state.peerName.isNotEmpty() ->
        (if (state.direction == "RECEIVE") "Réception de " else "Envoi vers ") + state.peerName
    else -> transferStatusLabel(state.status, state.direction)
}

/** Ligne de détail : pourcentage, vitesse et temps restant, ou le nom du fichier. */
fun transferDetail(state: ActiveTransferState): String = when (state.status) {
    "TRANSFERRING" -> listOf(
        "${(state.progress * 100).toInt()} %",
        formatSpeed(state.speedMbps),
        formatEta(state.etaSeconds)
    ).filter { it.isNotEmpty() }.joinToString(" · ")
    "FAILED" -> state.errorMessage ?: "Le transfert a échoué."
    "AWAITING_REMOTE_APPROVAL" -> "En attente de l'acceptation sur ${state.peerName.ifEmpty { "l'autre appareil" }}"
    else -> if (isTextTransfer(state)) "" else state.fileName
}

/**
 * Pastille « en direct » d'un transfert : elle flotte au-dessus de l'interface, sur tous les onglets.
 * [onClick] l'ouvre en grand (mobile) ; [trailing] reçoit les actions.
 */
@Composable
fun LiveTransferPill(
    state: ActiveTransferState,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    val failed = state.status == "FAILED"
    val done = state.status == "COMPLETED"
    val accent = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 12.dp,
        modifier = modifier
    ) {
        Row(
            Modifier
                .then(if (onClick != null) Modifier.clickable(onClickLabel = "Afficher le transfert", onClick = onClick) else Modifier)
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProgressRing(
                progress = when {
                    done || failed -> 1f
                    state.status == "TRANSFERRING" -> state.progress
                    else -> null
                },
                color = accent,
                strokeWidth = 3.dp,
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    when {
                        failed -> Icons.Outlined.ErrorOutline
                        done -> Icons.Outlined.Check
                        state.direction == "RECEIVE" -> Icons.Outlined.Download
                        else -> Icons.Outlined.Upload
                    },
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(Modifier.weight(1f).widthIn(min = 120.dp)) {
                Text(transferHeadline(state), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val detail = transferDetail(state)
                if (detail.isNotEmpty()) {
                    MonoText(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            trailing()
        }
    }
}

/** Grande tuile d'action (mobile) : icône en haut, libellé en bas. */
@Composable
fun ActionTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    emphasized: Boolean = false,
    supporting: String? = null,
    onClick: () -> Unit
) {
    val (fill, onFill) = if (emphasized) selectedDeviceColors()
    else MaterialTheme.colorScheme.surfaceContainerHigh to MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = fill,
        contentColor = onFill,
        modifier = modifier.focusRing(28.dp)
    ) {
        Column(Modifier.padding(18.dp).heightIn(min = 84.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp))
            Spacer(Modifier.height(18.dp))
            Column {
                Text(label, style = MaterialTheme.typography.titleMedium)
                if (supporting != null) {
                    Text(supporting, style = MaterialTheme.typography.bodySmall, color = LocalContentColor.current.copy(alpha = 0.8f))
                }
            }
        }
    }
}
