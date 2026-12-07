package com.example.encodalplayerpersonal.transfer

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** What a scanned Encodal QR code tells the sender: where to connect and the PIN. */
data class ScannedTarget(val host: String, val port: Int, val pin: String)

object QrCodes {
  private const val SCHEME = "encodal"

  /** [address] is "ip:port" as shown on the receiving device. */
  fun payload(address: String?, pin: String): String? {
    if (address.isNullOrBlank() || pin.length != 4) return null
    val host = address.substringBefore(':')
    val port = address.substringAfter(':', "").toIntOrNull() ?: return null
    if (host.isBlank()) return null
    return "$SCHEME://connect?h=${Uri.encode(host)}&p=$port&k=$pin"
  }

  fun parse(text: String): ScannedTarget? {
    val uri = runCatching { Uri.parse(text.trim()) }.getOrNull() ?: return null
    if (uri.scheme != SCHEME || uri.host != "connect") return null
    val host = uri.getQueryParameter("h")?.takeIf { it.isNotBlank() } ?: return null
    val port = uri.getQueryParameter("p")?.toIntOrNull()?.takeIf { it in 1..65535 } ?: return null
    val pin = uri.getQueryParameter("k")?.takeIf { it.length == 4 && it.all(Char::isDigit) } ?: return null
    return ScannedTarget(host, port, pin)
  }

  fun bitmap(text: String, sizePx: Int = 640): Bitmap {
    val hints = mapOf(EncodeHintType.MARGIN to 1, EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M)
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    val pixels = IntArray(sizePx * sizePx)
    for (y in 0 until sizePx) {
      val row = y * sizePx
      for (x in 0 until sizePx) pixels[row + x] = if (matrix[x, y]) Color.BLACK else Color.WHITE
    }
    return Bitmap.createBitmap(pixels, sizePx, sizePx, Bitmap.Config.ARGB_8888)
  }
}
