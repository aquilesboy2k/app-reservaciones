package mx.com.virtualhand.reservacion01

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import mx.com.virtualhand.reservacion01.model.ReservacionTenis
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TenisScreen(nav: androidx.navigation.NavController) {
    val db = FirebaseFirestore.getInstance()
    val user = FirebaseAuth.getInstance().currentUser

    var fechaSeleccionada by remember { mutableStateOf("2025-10-14") } // luego será dinámico
    var canchaSeleccionada by remember { mutableStateOf(1) }
    var horaSeleccionada by remember { mutableStateOf("18:00") }
    var reservaciones by remember { mutableStateOf(listOf<ReservacionTenis>()) }
    // Función para guardar reservación
    fun reservar() {
        if (user != null) {
            val nueva = ReservacionTenis(
                fecha = fechaSeleccionada,
                cancha = canchaSeleccionada,
                hora = horaSeleccionada,
                usuarioId = user.uid,
                usuarioNombre = user.displayName ?: "Usuario"
            )
            db.collection("reservaciones_tenis").add(nueva)
        }
    }
    // Función para cargar reservas del día
    suspend fun cargarReservaciones() {
        val snapshot = db.collection("reservaciones_tenis")
            .whereEqualTo("fecha", fechaSeleccionada)
            .get().await()

        reservaciones = snapshot.toObjects(ReservacionTenis::class.java)
    }
    LaunchedEffect(fechaSeleccionada) {
        cargarReservaciones()
    }


    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reservar Tenis") },
                navigationIcon = {
                    TextButton(onClick = { nav.popBackStack() }) {
                        Text("Atrás")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).padding(16.dp)) {
            // Selector de cancha
            Text("Selecciona cancha:")
            Row {
                (1..2).forEach { c ->
                    if (c % 2 == 0) {
                        Spacer(Modifier.height(12.dp))
                    }
                    Button(
                        onClick = { canchaSeleccionada = c },
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Text("Cancha Tenis $c")

                    }

                }
            }

            Spacer(Modifier.height(12.dp))

            // Selector de hora (ejemplo básico)
            Text("Selecciona hora:")
            Row {
                listOf("16:00", "17:00", "18:00", "19:00", "20:00").forEach { h ->
                    Button(
                        onClick = { horaSeleccionada = h },
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Text(h)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Button(onClick = { reservar() }) {
                Text("Reservar")
            }

            Spacer(Modifier.height(20.dp))

            Text("Reservaciones del día:")
            LazyColumn {
                items(reservaciones) { r ->
                    Text("Cancha ${r.cancha} - ${r.hora} - ${r.usuarioNombre}")
                }
            }
        }
    }
}

