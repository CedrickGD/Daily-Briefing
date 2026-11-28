package com.cedrickgd.morgenbriefing.i18n

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable

/**
 * Texts of the shared building blocks in `ui/components` (weather card with its hourly strip, list of days,
 * detail tiles and clothing row, news section header and footer, error details, loading skeleton), of the glass page chrome
 * in `ui/glass` and of the link helpers in `util/Links.kt`.
 */
interface ComponentStrings {
    // Weather card
    /** Screen-reader summary: "Vor der Tür in Bad Düben: 9°, gefühlt 8°, Nebel". */
    fun outsideDescription(place: String, temp: String, feels: String, condition: String): String

    // Hourly strip and list of days
    /** The strip's first column, the running hour. */
    val nowLabel: String
    /** The first row of the list of days. */
    val today: String
    /** One hour for a screen reader: "15 Uhr 21°, Regen 60 Prozent". */
    fun chartPoint(hour: Int, temp: String, rainPercent: Int?): String
    /** Spoken: "Regen 60 Prozent". */
    fun rainChance(percent: Int): String
    /** Spoken: "2° bis 9°". */
    fun tempRange(min: String, max: String): String

    // Detail tiles
    val feelsLabel: String
    val windLabel: String
    val humidityLabel: String
    val uvLabel: String
    val visibilityLabel: String
    val sunriseLabel: String
    val sunsetLabel: String
    fun kmh(value: Int): String
    fun km(value: String): String
    /** How the felt temperature compares with the measured one: "3° kälter", "2° wärmer", "wie gemessen". */
    fun feelsDelta(degrees: Int): String
    /** Under the wind: "Böen 32 km/h". */
    fun gusts(value: Int): String
    /** The WHO bands of the UV index, low to extreme (five words). */
    val uvBands: List<String>

    // Clothing
    val clothingTitle: String

    // News section header and page footer
    val farewell: String

    // Loading skeleton
    val loadingBriefing: String

    // Error details
    val details: String
    val showDetails: String
    val hideDetails: String
    val expanded: String
    val collapsed: String
    val errorDetailsClip: String
    val detailsCopied: String
    val copy: String

    // Links
    val linkCannotOpen: String
    val shareChooser: String
    val shareUnavailable: String
    val noBrowser: String

    // Glass page chrome
    /** Screen-reader action of the tappable top bar ("double-tap to …"). */
    val scrollToTop: String

    companion object {
        fun of(lang: AppLanguage): ComponentStrings = when (lang) {
            AppLanguage.DE -> De
            AppLanguage.EN -> En
            AppLanguage.FR -> Fr
            AppLanguage.ES -> Es
            AppLanguage.IT -> It
        }
    }

    private object De : ComponentStrings {
        override fun outsideDescription(place: String, temp: String, feels: String, condition: String) =
            "Vor der Tür in $place: $temp, gefühlt $feels, $condition"
        override val nowLabel = "Jetzt"
        override val today = "Heute"
        override fun chartPoint(hour: Int, temp: String, rainPercent: Int?) =
            "$hour Uhr $temp" + (rainPercent?.let { ", ${rainChance(it)}" } ?: "")
        override fun rainChance(percent: Int) = "Regen $percent Prozent"
        override fun tempRange(min: String, max: String) = "$min bis $max"
        override val feelsLabel = "Gefühlt"
        override val windLabel = "Wind"
        override val humidityLabel = "Luftfeuchte"
        override val uvLabel = "UV-Index"
        override val visibilityLabel = "Sicht"
        override val sunriseLabel = "Aufgang"
        override val sunsetLabel = "Untergang"
        override fun kmh(value: Int) = "$value km/h"
        override fun km(value: String) = "$value km"
        override fun feelsDelta(degrees: Int) = when {
            degrees < 0 -> "${-degrees}° kälter"
            degrees > 0 -> "$degrees° wärmer"
            else -> "wie gemessen"
        }
        override fun gusts(value: Int) = "Böen $value km/h"
        override val uvBands = listOf("niedrig", "mäßig", "hoch", "sehr hoch", "extrem")
        override val clothingTitle = "Anziehen"
        override val farewell = "Bis später"
        override val loadingBriefing = "Dein Briefing wird geladen"
        override val details = "Details"
        override val showDetails = "Details zeigen"
        override val hideDetails = "Details ausblenden"
        override val expanded = "aufgeklappt"
        override val collapsed = "zugeklappt"
        override val errorDetailsClip = "Fehlerdetails"
        override val detailsCopied = "Details kopiert"
        override val copy = "Kopieren"
        override val linkCannotOpen = "Dieser Link lässt sich nicht öffnen."
        override val shareChooser = "Meldung teilen"
        override val shareUnavailable = "Teilen ist auf diesem Gerät gerade nicht möglich."
        override val noBrowser = "Kein Browser gefunden, der den Link öffnen kann."
        override val scrollToTop = "Nach oben scrollen"
    }

    private object En : ComponentStrings {
        private fun at(hour: Int) = FormatStrings.of(AppLanguage.EN).hour(hour)
        override fun outsideDescription(place: String, temp: String, feels: String, condition: String) =
            "Outside in $place: $temp, feels like $feels, $condition"
        override val nowLabel = "Now"
        override val today = "Today"
        override fun chartPoint(hour: Int, temp: String, rainPercent: Int?) =
            "${at(hour)} $temp" + (rainPercent?.let { ", ${rainChance(it)}" } ?: "")
        override fun rainChance(percent: Int) = "rain $percent percent"
        override fun tempRange(min: String, max: String) = "$min to $max"
        override val feelsLabel = "Feels like"
        override val windLabel = "Wind"
        override val humidityLabel = "Humidity"
        override val uvLabel = "UV index"
        override val visibilityLabel = "Visibility"
        override val sunriseLabel = "Sunrise"
        override val sunsetLabel = "Sunset"
        override fun kmh(value: Int) = "$value km/h"
        override fun km(value: String) = "$value km"
        override fun feelsDelta(degrees: Int) = when {
            degrees < 0 -> "${-degrees}° colder"
            degrees > 0 -> "$degrees° warmer"
            else -> "as measured"
        }
        override fun gusts(value: Int) = "Gusts $value km/h"
        override val uvBands = listOf("low", "moderate", "high", "very high", "extreme")
        override val clothingTitle = "What to wear"
        override val farewell = "See you later"
        override val loadingBriefing = "Loading your briefing"
        override val details = "Details"
        override val showDetails = "Show details"
        override val hideDetails = "Hide details"
        override val expanded = "expanded"
        override val collapsed = "collapsed"
        override val errorDetailsClip = "Error details"
        override val detailsCopied = "Details copied"
        override val copy = "Copy"
        override val linkCannotOpen = "This link can't be opened."
        override val shareChooser = "Share story"
        override val shareUnavailable = "Sharing isn't possible on this device right now."
        override val noBrowser = "No browser found that can open the link."
        override val scrollToTop = "Scroll to top"
    }

    private object Fr : ComponentStrings {
        override fun outsideDescription(place: String, temp: String, feels: String, condition: String) =
            "Dehors à $place : $temp, ressenti $feels, $condition"
        override val nowLabel = "Maint."
        override val today = "Auj."
        override fun chartPoint(hour: Int, temp: String, rainPercent: Int?) =
            "$hour h $temp" + (rainPercent?.let { ", ${rainChance(it)}" } ?: "")
        override fun rainChance(percent: Int) = "pluie $percent pour cent"
        override fun tempRange(min: String, max: String) = "de $min à $max"
        override val feelsLabel = "Ressenti"
        override val windLabel = "Vent"
        override val humidityLabel = "Humidité"
        override val uvLabel = "Indice UV"
        override val visibilityLabel = "Visibilité"
        override val sunriseLabel = "Lever"
        override val sunsetLabel = "Coucher"
        override fun kmh(value: Int) = "$value km/h"
        override fun km(value: String) = "$value km"
        override fun feelsDelta(degrees: Int) = when {
            degrees < 0 -> "${-degrees}° de moins"
            degrees > 0 -> "$degrees° de plus"
            else -> "comme mesuré"
        }
        override fun gusts(value: Int) = "Rafales $value km/h"
        override val uvBands = listOf("faible", "modéré", "élevé", "très élevé", "extrême")
        override val clothingTitle = "Quoi porter"
        override val farewell = "À plus tard"
        override val loadingBriefing = "Chargement de ton briefing"
        override val details = "Détails"
        override val showDetails = "Afficher les détails"
        override val hideDetails = "Masquer les détails"
        override val expanded = "déplié"
        override val collapsed = "replié"
        override val errorDetailsClip = "Détails de l'erreur"
        override val detailsCopied = "Détails copiés"
        override val copy = "Copier"
        override val linkCannotOpen = "Impossible d'ouvrir ce lien."
        override val shareChooser = "Partager l'article"
        override val shareUnavailable = "Le partage n'est pas possible sur cet appareil pour le moment."
        override val noBrowser = "Aucun navigateur trouvé pour ouvrir le lien."
        override val scrollToTop = "Revenir en haut"
    }

    private object Es : ComponentStrings {
        override fun outsideDescription(place: String, temp: String, feels: String, condition: String) =
            "Fuera en $place: $temp, sensación $feels, $condition"
        override val nowLabel = "Ahora"
        override val today = "Hoy"
        override fun chartPoint(hour: Int, temp: String, rainPercent: Int?) =
            "$hour h $temp" + (rainPercent?.let { ", ${rainChance(it)}" } ?: "")
        override fun rainChance(percent: Int) = "lluvia $percent por ciento"
        override fun tempRange(min: String, max: String) = "de $min a $max"
        override val feelsLabel = "Sensación"
        override val windLabel = "Viento"
        override val humidityLabel = "Humedad"
        override val uvLabel = "Índice UV"
        override val visibilityLabel = "Visibilidad"
        override val sunriseLabel = "Amanecer"
        override val sunsetLabel = "Atardecer"
        override fun kmh(value: Int) = "$value km/h"
        override fun km(value: String) = "$value km"
        override fun feelsDelta(degrees: Int) = when {
            degrees < 0 -> "${-degrees}° menos"
            degrees > 0 -> "$degrees° más"
            else -> "igual que la real"
        }
        override fun gusts(value: Int) = "Ráfagas $value km/h"
        override val uvBands = listOf("bajo", "moderado", "alto", "muy alto", "extremo")
        override val clothingTitle = "Qué ponerse"
        override val farewell = "Hasta luego"
        override val loadingBriefing = "Cargando tu briefing"
        override val details = "Detalles"
        override val showDetails = "Mostrar detalles"
        override val hideDetails = "Ocultar detalles"
        override val expanded = "desplegado"
        override val collapsed = "plegado"
        override val errorDetailsClip = "Detalles del error"
        override val detailsCopied = "Detalles copiados"
        override val copy = "Copiar"
        override val linkCannotOpen = "Este enlace no se puede abrir."
        override val shareChooser = "Compartir noticia"
        override val shareUnavailable = "Ahora mismo no se puede compartir en este dispositivo."
        override val noBrowser = "No se encontró ningún navegador que pueda abrir el enlace."
        override val scrollToTop = "Volver arriba"
    }

    private object It : ComponentStrings {
        override fun outsideDescription(place: String, temp: String, feels: String, condition: String) =
            "Fuori a $place: $temp, percepita $feels, $condition"
        override val nowLabel = "Ora"
        override val today = "Oggi"
        override fun chartPoint(hour: Int, temp: String, rainPercent: Int?) =
            "ore $hour $temp" + (rainPercent?.let { ", ${rainChance(it)}" } ?: "")
        override fun rainChance(percent: Int) = "pioggia $percent per cento"
        override fun tempRange(min: String, max: String) = "da $min a $max"
        override val feelsLabel = "Percepita"
        override val windLabel = "Vento"
        override val humidityLabel = "Umidità"
        override val uvLabel = "Indice UV"
        override val visibilityLabel = "Visibilità"
        override val sunriseLabel = "Alba"
        override val sunsetLabel = "Tramonto"
        override fun kmh(value: Int) = "$value km/h"
        override fun km(value: String) = "$value km"
        override fun feelsDelta(degrees: Int) = when {
            degrees < 0 -> "${-degrees}° in meno"
            degrees > 0 -> "$degrees° in più"
            else -> "come misurata"
        }
        override fun gusts(value: Int) = "Raffiche $value km/h"
        override val uvBands = listOf("basso", "moderato", "alto", "molto alto", "estremo")
        override val clothingTitle = "Cosa mettere"
        override val farewell = "A più tardi"
        override val loadingBriefing = "Caricamento del tuo briefing"
        override val details = "Dettagli"
        override val showDetails = "Mostra dettagli"
        override val hideDetails = "Nascondi dettagli"
        override val expanded = "espanso"
        override val collapsed = "compresso"
        override val errorDetailsClip = "Dettagli dell'errore"
        override val detailsCopied = "Dettagli copiati"
        override val copy = "Copia"
        override val linkCannotOpen = "Impossibile aprire questo link."
        override val shareChooser = "Condividi notizia"
        override val shareUnavailable = "Al momento non è possibile condividere su questo dispositivo."
        override val noBrowser = "Nessun browser trovato per aprire il link."
        override val scrollToTop = "Torna su"
    }
}

@Composable
@ReadOnlyComposable
fun componentStrings(): ComponentStrings = ComponentStrings.of(LocalAppLanguage.current)
