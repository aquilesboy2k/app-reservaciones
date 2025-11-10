package mx.com.virtualhand.reservacion01

import android.widget.NumberPicker
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigation.NavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import mx.com.virtualhand.reservacion01.core.millisToLocalDateSafe
import mx.com.virtualhand.reservacion01.core.yyyyMMdd
import mx.com.virtualhand.reservacion01.model.ReservacionPadel
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import androidx.compose.animation.*

/* ================== Config ================== */
private val HORA_APERTURA: LocalTime = LocalTime.of(8, 0)
private val HORA_CIERRE: LocalTime   = LocalTime.of(20, 0)
private const val STEP_MINUTES = 60
private const val NUM_CANCHAS = 2

private fun horaSeleccionadaEnFormato(display: String): String {
    val inFmt = DateTimeFormatter.ofPattern("hh:mm a")
    val outFmt = DateTimeFormatter.ofPattern("HH:mm")
    val t = LocalTime.parse(display, inFmt)
    return t.format(outFmt)
}
private fun generarSlots(
    apertura: LocalTime = HORA_APERTURA,
    cierre: LocalTime = HORA_CIERRE,
    stepMin: Int = STEP_MINUTES
): List<String> {
    val fmt = DateTimeFormatter.ofPattern("hh:mm a")
    val out = mutableListOf<String>()
    var t = apertura
    while (!t.isAfter(cierre)) {
        out += t.format(fmt)
        t = t.plusMinutes(stepMin.toLong())
    }
    return out
}
private data class ReservaUi(val id: String, val r: ReservacionPadel)

/* ================== UI principal ================== */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PadelScreen(nav: NavController) {
    val db = remember { FirebaseFirestore.getInstance() }
    val auth = remember { FirebaseAuth.getInstance() }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var cancha by remember { mutableStateOf(1) }
    val slots = remember { generarSlots() }
    var slotIndex by remember { mutableStateOf(0) }

    val dpState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
    val fechaLD: LocalDate = remember(dpState.selectedDateMillis) {
        millisToLocalDateSafe(dpState.selectedDateMillis ?: System.currentTimeMillis())
    }
    val fecha = fechaLD.yyyyMMdd()

    var reservasDia by remember { mutableStateOf<List<ReservaUi>>(emptyList()) }
    LaunchedEffect(fecha) { reservasDia = cargarDelDiaUi(db, fecha) }

    val horaPretty = slots.getOrNull(slotIndex) ?: ""
    val horaDb = remember(horaPretty) { if (horaPretty.isNotEmpty()) horaSeleccionadaEnFormato(horaPretty) else "" }
    val ocupante: String? = remember(reservasDia, cancha, horaDb) {
        reservasDia.firstOrNull { it.r.cancha == cancha && it.r.hora == horaDb }?.r?.usuarioNombre
    }

    val puedoReservar = ocupante == null && horaDb.isNotBlank()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reservar Pádel") },
                navigationIcon = { TextButton(onClick = { nav.popBackStack() }) { Text("Atrás") } }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        // --- Botón SIEMPRE visible ---
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Cancha $cancha • ${horaPretty.ifBlank { "--:--" }}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Button(
                        enabled = puedoReservar,
                        onClick = {
                            scope.launch {
                                val uid = auth.currentUser?.uid
                                val nombre = auth.currentUser?.displayName ?: "Usuario"
                                if (uid == null) {
                                    snackbar.showSnackbar("Inicia sesión para reservar")
                                    return@launch
                                }
                                val horaElegidaPretty = slots.getOrNull(slotIndex) ?: return@launch
                                val horaDB = horaSeleccionadaEnFormato(horaElegidaPretty)

                                if (existeDuplicado(db, cancha, fecha, horaDB)) {
                                    snackbar.showSnackbar("Ese horario ya está ocupado en la cancha $cancha")
                                    return@launch
                                }
                                val ok = guardarReserva(
                                    db, ReservacionPadel(
                                        fecha = fecha,
                                        cancha = cancha,
                                        hora = horaDB,
                                        usuarioId = uid,
                                        usuarioNombre = nombre
                                    )
                                )
                                if (ok) {
                                    snackbar.showSnackbar("¡Reserva creada!")
                                    reservasDia = cargarDelDiaUi(db, fecha)
                                } else {
                                    snackbar.showSnackbar("Error al guardar la reservación")
                                }
                            }
                        }
                    ) { Text("Reservar") }
                }
            }
        },
        // Evita que el contenido se meta debajo de barras
        contentWindowInsets = WindowInsets.safeDrawing
    ) { padding ->

        // --- TODO: CUERPO SCROLLEABLE ---
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            // Deja espacio para que el contenido no quede tapado por la bottomBar
            contentPadding = PaddingValues(bottom = 96.dp, top = 8.dp, start = 16.dp, end = 16.dp)
        ) {

            // Calendario
            item {
                DatePicker(
                    state = dpState,
                    showModeToggle = false,
                    title = { Text("Selecciona la fecha") }
                )
            }

            // Banner “ocupado”
            if (ocupante != null) {
                item {
                    AlertBannerAutoHide(
                        text = "Este horario ya está reservado por $ocupante",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            // Ruedas
            item {
                Column {
                    Text("Selecciona cancha y hora:", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Cancha", fontWeight = FontWeight.SemiBold)
                            CourtWheel(value = cancha, onValueChange = { cancha = it })
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Hora", fontWeight = FontWeight.SemiBold)
                            TimeWheel(
                                slots = slots,
                                selectedIndex = slotIndex,
                                onIndexChange = { slotIndex = it }
                            )
                            if (ocupante != null) {
                                Text("Ocupado", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // Título lista
            item {
                Text(
                    "Reservaciones del ${fechaLD.dayOfMonth}/${fechaLD.monthValue}/${fechaLD.year} - Cancha $cancha",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Lista de reservas (scrollea junto con todo)
            items(
                reservasDia
                    .filter { it.r.cancha == cancha }
                    .sortedBy { it.r.hora }
            ) { item ->
                ReservaCard(
                    r = item.r,
                    showCancel = (item.r.usuarioId == auth.currentUser?.uid),
                    onCancel = {
                        scope.launch {
                            val ok = cancelarReserva(db, item.id)
                            if (ok) {
                                snackbar.showSnackbar("Reserva cancelada")
                                reservasDia = cargarDelDiaUi(db, fecha)
                            } else {
                                snackbar.showSnackbar("No se pudo cancelar")
                            }
                        }
                    }
                )
            }
        }
    }
}

/* ================== UI Helpers ================== */

@Composable
private fun AlertBannerAutoHide(
    text: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    durationMillis: Long = 2000L // ⏱ 2 segundos
) {
    var visible by remember { mutableStateOf(true) }

    // Efecto: ocultar después del tiempo indicado
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(durationMillis)
        visible = false
    }

    // Animación de aparición/desaparición
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        ElevatedCard(
            colors = CardDefaults.elevatedCardColors(
                containerColor = containerColor,
                contentColor = contentColor
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Warning, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Text(text)
            }
        }
    }
}




@Composable
private fun CourtWheel(value: Int, onValueChange: (Int) -> Unit, maxCourt: Int = NUM_CANCHAS) {
    AndroidView(
        modifier = Modifier.height(140.dp).width(90.dp),
        factory = { ctx ->
            NumberPicker(ctx).apply {
                minValue = 1
                maxValue = maxCourt
                wrapSelectorWheel = false
                this.value = value
                setOnValueChangedListener { _, _, newVal -> onValueChange(newVal) }
            }
        },
        update = { picker -> if (picker.value != value) picker.value = value }
    )
}

@Composable
private fun TimeWheel(
    slots: List<String>,
    selectedIndex: Int,
    onIndexChange: (Int) -> Unit
) {
    AndroidView(
        modifier = Modifier.height(140.dp).width(140.dp),
        factory = { ctx ->
            NumberPicker(ctx).apply {
                minValue = 0
                maxValue = (slots.size - 1).coerceAtLeast(0)
                displayedValues = slots.toTypedArray()
                wrapSelectorWheel = false
                value = selectedIndex.coerceIn(0, maxValue)
                setOnValueChangedListener { _, _, i -> onIndexChange(i) }
            }
        },
        update = { picker ->
            val max = (slots.size - 1).coerceAtLeast(0)
            if (picker.maxValue != max) {
                picker.maxValue = max
                picker.displayedValues = slots.toTypedArray()
            }
            val target = selectedIndex.coerceIn(0, max)
            if (picker.value != target) picker.value = target
        }
    )
}

@Composable
private fun ReservaCard(
    r: ReservacionPadel,
    showCancel: Boolean,
    onCancel: () -> Unit
) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.SportsTennis, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = "Cancha ${r.cancha ?: 0} — ${r.hora ?: ""}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(text = r.usuarioNombre ?: "—", style = MaterialTheme.typography.bodyMedium)
            }
            if (showCancel) {
                AssistChip(onClick = onCancel, label = { Text("Cancelar") })
            }
        }
    }
}

/* ================== Firestore ops ================== */

private suspend fun cargarDelDiaUi(
    db: FirebaseFirestore,
    fecha: String
): List<ReservaUi> {
    val snap = db.collection("reservaciones_padel")
        .whereEqualTo("fecha", fecha)
        .orderBy("cancha", Query.Direction.ASCENDING)
        .orderBy("hora", Query.Direction.ASCENDING)
        .get()
        .await()

    return snap.documents.mapNotNull { d ->
        val obj = d.toObject(ReservacionPadel::class.java) ?: return@mapNotNull null
        ReservaUi(id = d.id, r = obj)
    }
}

private suspend fun existeDuplicado(
    db: FirebaseFirestore,
    cancha: Int,
    fecha: String,
    hora: String
): Boolean {
    val snap = db.collection("reservaciones_padel")
        .whereEqualTo("cancha", cancha)
        .whereEqualTo("fecha", fecha)
        .whereEqualTo("hora", hora)
        .limit(1)
        .get()
        .await()
    return !snap.isEmpty
}

private suspend fun guardarReserva(db: FirebaseFirestore, r: ReservacionPadel): Boolean {
    return try {
        db.collection("reservaciones_padel").add(r).await()
        true
    } catch (_: Exception) { false }
}

private suspend fun cancelarReserva(db: FirebaseFirestore, docId: String): Boolean {
    return try {
        db.collection("reservaciones_padel").document(docId).delete().await()
        true
    } catch (_: Exception) { false }
}
