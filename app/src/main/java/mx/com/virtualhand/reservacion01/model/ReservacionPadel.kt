package mx.com.virtualhand.reservacion01.model

data class ReservacionPadel(
    var fecha: String = "",         // "yyyy-MM-dd"
    var cancha: Int? = null,        // 1 o 2
    var hora: String = "",          // "18:00"
    var usuarioId: String? = null,  // UID firebase
    var usuarioNombre: String? = null
)
