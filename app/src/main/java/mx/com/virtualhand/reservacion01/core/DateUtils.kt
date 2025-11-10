package mx.com.virtualhand.reservacion01.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ZONE = ZoneId.systemDefault()
private val FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.getDefault())
//Hola mundo
fun millisToLocalDateSafe(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atZone(ZONE).toLocalDate()

fun LocalDate.yyyyMMdd(): String = this.format(FMT)
