package com.example.data

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.util.Base64
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import org.json.JSONArray
import org.json.JSONObject

enum class CloneImportMode(val title: String, val description: String) {
  MERGE("Merge Safely", "Keeps your existing titles, adds new ones & updates matches."),
  REPLACE("Replace All", "Replaces this device's list with the incoming backup."),
}

data class CloneImportResult(
  val addedCount: Int,
  val updatedCount: Int,
  val totalEntries: Int,
)

data class ExportedSeason(
  val seasonNumber: Int,
  val name: String,
  val totalEpisodes: Int,
  val watchedEpisodes: Int,
  val isComingSoon: Boolean,
  val releaseNote: String,
)

data class ExportedEntry(
  val syncId: String,
  val title: String,
  val genreTags: String,
  val status: String,
  val mediaType: String,
  val parentSyncId: String?,
  val coverTintHex: Long,
  val coverStyleIndex: Int,
  val manualRatingNormalized: Float,
  val useCriteriaBreakdown: Boolean,
  val criteriaScoresByName: Map<String, Float>,
  val notes: String,
  val isPinned: Boolean,
  val customOrder: Int,
  val updatedAt: Long,
  val seasons: List<ExportedSeason>,
)

data class CloneTransferBundle(
  val schemaVersion: Int = 1,
  val exportedAt: Long = System.currentTimeMillis(),
  val config: AppConfigEntity? = null,
  val criteria: List<RatingCriterionEntity> = emptyList(),
  val entries: List<ExportedEntry> = emptyList(),
) {
  val animeCount: Int
    get() = entries.count { it.mediaType != MediaType.MOVIE.name }

  val movieCount: Int
    get() = entries.count { it.mediaType == MediaType.MOVIE.name }

  val seasonCount: Int
    get() = entries.sumOf { it.seasons.size }
}

data class QrPayloadInfo(
  val qrPayload: String,
  val jsonPayload: String,
  val fitsInSingleQr: Boolean,
)

object TransferSerializer {
  private const val QR_PREFIX = "MALZ1:"
  const val MAX_QR_CHAR_LIMIT = 2400

  fun buildBundle(
    entries: List<AnimeWithSeasons>,
    criteria: List<RatingCriterionEntity>,
    config: AppConfigEntity,
  ): CloneTransferBundle {
    val idToSyncId = entries.associate { it.anime.id to it.anime.syncId }
    val criterionIdToName = criteria.associate { it.id to it.name }

    val exportedEntries =
      entries.map { item ->
        val rawScores = parseCriteriaScores(item.anime.criteriaScoresJson)
        val namedScores =
          rawScores.entries.mapNotNull { (critId, value) ->
            criterionIdToName[critId]?.let { it to value }
          }.toMap()

        ExportedEntry(
          syncId = item.anime.syncId,
          title = item.anime.title,
          genreTags = item.anime.genreTags,
          status = item.anime.status,
          mediaType = item.anime.mediaType,
          parentSyncId = item.anime.parentAnimeId?.let { idToSyncId[it] },
          coverTintHex = item.anime.coverTintHex,
          coverStyleIndex = item.anime.coverStyleIndex,
          manualRatingNormalized = item.anime.manualRatingNormalized,
          useCriteriaBreakdown = item.anime.useCriteriaBreakdown,
          criteriaScoresByName = namedScores,
          notes = item.anime.notes,
          isPinned = item.anime.isPinned,
          customOrder = item.anime.customOrder,
          updatedAt = item.anime.updatedAt,
          seasons =
            item.sortedSeasons.map { s ->
              ExportedSeason(
                seasonNumber = s.seasonNumber,
                name = s.name,
                totalEpisodes = s.totalEpisodes,
                watchedEpisodes = s.watchedEpisodes,
                isComingSoon = s.isComingSoon,
                releaseNote = s.releaseNote,
              )
            },
        )
      }

    return CloneTransferBundle(
      schemaVersion = 1,
      exportedAt = System.currentTimeMillis(),
      config = config,
      criteria = criteria,
      entries = exportedEntries,
    )
  }

  fun encodeJson(bundle: CloneTransferBundle, pretty: Boolean = false): String {
    val root = JSONObject()
    root.put("v", bundle.schemaVersion)
    root.put("at", bundle.exportedAt)

    bundle.config?.let { cfg ->
      val c = JSONObject()
      c.put("title", cfg.collectionTitle)
      c.put("sub", cfg.collectionSubtitle)
      c.put("scale", cfg.ratingScaleMode)
      c.put("tiers", cfg.tierLabels)
      c.put("accent", cfg.accentColorHex)
      c.put("compact", cfg.compactCards)
      c.put("auto", cfg.autoCompleteWhenAllWatched)
      c.put("sort", cfg.activeSortOption)
      c.put("statusLabels", cfg.customStatusLabels)
      root.put("cfg", c)
    }

    val critArr = JSONArray()
    bundle.criteria.forEach { cr ->
      val o = JSONObject()
      o.put("n", cr.name)
      o.put("w", cr.weight.toDouble())
      o.put("e", cr.isEnabled)
      o.put("o", cr.sortOrder)
      critArr.put(o)
    }
    root.put("crit", critArr)

    val entriesArr = JSONArray()
    bundle.entries.forEach { e ->
      val eo = JSONObject()
      eo.put("sid", e.syncId)
      eo.put("t", e.title)
      if (e.genreTags.isNotEmpty()) eo.put("g", e.genreTags)
      eo.put("st", e.status)
      eo.put("mt", e.mediaType)
      if (!e.parentSyncId.isNullOrBlank()) eo.put("psid", e.parentSyncId)
      eo.put("tint", e.coverTintHex)
      eo.put("style", e.coverStyleIndex)
      eo.put("mr", e.manualRatingNormalized.toDouble())
      eo.put("uc", e.useCriteriaBreakdown)
      if (e.criteriaScoresByName.isNotEmpty()) {
        val csObj = JSONObject()
        e.criteriaScoresByName.forEach { (k, v) -> csObj.put(k, v.toDouble()) }
        eo.put("cs", csObj)
      }
      if (e.notes.isNotEmpty()) eo.put("n", e.notes)
      if (e.isPinned) eo.put("pin", true)
      eo.put("ord", e.customOrder)
      eo.put("upd", e.updatedAt)

      val sArr = JSONArray()
      e.seasons.forEach { s ->
        val so = JSONObject()
        so.put("num", s.seasonNumber)
        so.put("nm", s.name)
        so.put("tot", s.totalEpisodes)
        so.put("wat", s.watchedEpisodes)
        if (s.isComingSoon) so.put("soon", true)
        if (s.releaseNote.isNotEmpty()) so.put("rel", s.releaseNote)
        sArr.put(so)
      }
      eo.put("ss", sArr)
      entriesArr.put(eo)
    }
    root.put("items", entriesArr)

    return if (pretty) root.toString(2) else root.toString()
  }

  fun buildQrPayload(bundle: CloneTransferBundle): QrPayloadInfo {
    val compactJson = encodeJson(bundle, pretty = false)
    val prettyJson = encodeJson(bundle, pretty = true)
    val compressed = gzipString(compactJson)
    val b64 = Base64.encodeToString(compressed, Base64.NO_WRAP)
    val qrString = "$QR_PREFIX$b64"
    return QrPayloadInfo(
      qrPayload = qrString,
      jsonPayload = prettyJson,
      fitsInSingleQr = qrString.length <= MAX_QR_CHAR_LIMIT,
    )
  }

  fun decodeTransferPayload(rawInput: String): Result<CloneTransferBundle> = runCatching {
    val trimmed = rawInput.trim()
    require(trimmed.isNotEmpty()) { "Transfer payload is empty." }

    val jsonString =
      if (trimmed.startsWith(QR_PREFIX)) {
        val b64 = trimmed.removePrefix(QR_PREFIX)
        val gzBytes = Base64.decode(b64, Base64.DEFAULT)
        gunzipBytes(gzBytes)
      } else {
        trimmed
      }

    val root = JSONObject(jsonString)
    val version = root.optInt("v", 1)
    val exportedAt = root.optLong("at", System.currentTimeMillis())

    val config =
      root.optJSONObject("cfg")?.let { c ->
        AppConfigEntity(
          id = 1,
          collectionTitle = c.optString("title", "My Anime List").ifBlank { "My Anime List" },
          collectionSubtitle =
            c.optString("sub", "Black & Purple Anime Tracker").ifBlank {
              "Black & Purple Anime Tracker"
            },
          ratingScaleMode = c.optString("scale", RatingScaleMode.TEN_POINT.name),
          tierLabels = c.optString("tiers", "S+,S,A,B,C,D"),
          accentColorHex = c.optLong("accent", 0xFFB366FF),
          compactCards = c.optBoolean("compact", false),
          autoCompleteWhenAllWatched = c.optBoolean("auto", true),
          activeSortOption = c.optString("sort", SortOption.CUSTOM_ORDER.name),
          customStatusLabels = c.optString("statusLabels", ""),
        )
      }

    val criteria = mutableListOf<RatingCriterionEntity>()
    val critArr = root.optJSONArray("crit")
    if (critArr != null) {
      for (i in 0 until critArr.length()) {
        val co = critArr.getJSONObject(i)
        criteria.add(
          RatingCriterionEntity(
            name = co.optString("n", "Criterion ${i + 1}"),
            weight = co.optDouble("w", 1.0).toFloat(),
            isEnabled = co.optBoolean("e", true),
            sortOrder = co.optInt("o", i),
          )
        )
      }
    }

    val entries = mutableListOf<ExportedEntry>()
    val itemsArr = root.optJSONArray("items") ?: JSONArray()
    for (i in 0 until itemsArr.length()) {
      val eo = itemsArr.getJSONObject(i)
      val scoresMap = mutableMapOf<String, Float>()
      eo.optJSONObject("cs")?.let { csObj ->
        val keys = csObj.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          scoresMap[k] = csObj.optDouble(k, 8.0).toFloat()
        }
      }

      val seasons = mutableListOf<ExportedSeason>()
      val sArr = eo.optJSONArray("ss")
      if (sArr != null) {
        for (j in 0 until sArr.length()) {
          val so = sArr.getJSONObject(j)
          seasons.add(
            ExportedSeason(
              seasonNumber = so.optInt("num", j + 1),
              name = so.optString("nm", "Season ${j + 1}"),
              totalEpisodes = so.optInt("tot", 1),
              watchedEpisodes = so.optInt("wat", 0),
              isComingSoon = so.optBoolean("soon", false),
              releaseNote = so.optString("rel", ""),
            )
          )
        }
      }

      entries.add(
        ExportedEntry(
          syncId = eo.optString("sid", ""),
          title = eo.optString("t", "").ifBlank { "Untitled Entry" },
          genreTags = eo.optString("g", ""),
          status = WatchStatus.fromName(eo.optString("st", WatchStatus.WATCHING.name)).name,
          mediaType = MediaType.fromName(eo.optString("mt", MediaType.ANIME.name)).name,
          parentSyncId = eo.optString("psid", "").ifBlank { null },
          coverTintHex = eo.optLong("tint", 0xFF7B2CBF),
          coverStyleIndex = eo.optInt("style", 0),
          manualRatingNormalized = eo.optDouble("mr", -1.0).toFloat(),
          useCriteriaBreakdown = eo.optBoolean("uc", false),
          criteriaScoresByName = scoresMap,
          notes = eo.optString("n", ""),
          isPinned = eo.optBoolean("pin", false),
          customOrder = eo.optInt("ord", i),
          updatedAt = eo.optLong("upd", System.currentTimeMillis()),
          seasons = seasons,
        )
      )
    }

    CloneTransferBundle(
      schemaVersion = version,
      exportedAt = exportedAt,
      config = config,
      criteria = criteria,
      entries = entries,
    )
  }

  fun generateQrBitmap(content: String, sizePx: Int = 720): Bitmap? =
    runCatching {
        val hints =
          mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L,
            EncodeHintType.MARGIN to 2,
            EncodeHintType.CHARACTER_SET to "UTF-8",
          )
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val pixels = IntArray(sizePx * sizePx)
        val darkModule = AndroidColor.rgb(12, 8, 22)
        val lightModule = AndroidColor.WHITE
        for (y in 0 until sizePx) {
          val offset = y * sizePx
          for (x in 0 until sizePx) {
            pixels[offset + x] = if (matrix[x, y]) darkModule else lightModule
          }
        }
        Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
          setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
        }
      }
      .getOrNull()

  fun decodeQrFromBitmap(bitmap: Bitmap): String? =
    runCatching {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val source = RGBLuminanceSource(width, height, pixels)
        val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
        val hints = mapOf(DecodeHintType.TRY_HARDER to true)
        QRCodeReader().decode(binaryBitmap, hints).text
      }
      .getOrNull()

  private fun gzipString(input: String): ByteArray {
    val bos = ByteArrayOutputStream()
    GZIPOutputStream(bos).use { it.write(input.toByteArray(Charsets.UTF_8)) }
    return bos.toByteArray()
  }

  private fun gunzipBytes(bytes: ByteArray): String {
    GZIPInputStream(ByteArrayInputStream(bytes)).use { gis ->
      return gis.bufferedReader(Charsets.UTF_8).readText()
    }
  }
}
