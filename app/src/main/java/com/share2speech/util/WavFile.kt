package com.share2speech.util

/**
 * Escriptor mínim de fitxers WAV (PCM 16-bit, RIFF).
 *
 * Objecte **pur** (només `java.io`): es pot provar a la JVM amb [WavFileTest].
 * S'usa per guardar l'àudio generat per TextToSpeech (capturat amb MediaProjection)
 * abans de compartir-lo o desar-lo.
 */
object WavFile {

    /**
     * Escriu un WAV PCM mono 16-bit. El capçalera s'escriu al final amb la durada real,
     * de manera que el fitxer és vàlid encara que l'escriptura s'avorti a mitja.
     *
     * @param file fitxer de destí (sobreescrit si ja existeix).
     * @param pcm dades PCM 16-bit little-endian (el que produeix AudioRecord).
     * @param sampleRate freqüència de mostreig en Hz (p. ex. 48.000).
     */
    fun write(file: java.io.File, pcm: ByteArray, sampleRate: Int) {
        require(sampleRate > 0) { "sampleRate ha de ser positiu" }
        file.parentFile?.mkdirs()
        java.io.RandomAccessFile(file, "rw").use { out ->
            out.setLength(0)
            // Capçalera placeholder de 44 bytes; els camps de mida es ompliran al final.
            // (La subcapçalera fmt ocupa 16 bytes: 2+2+4+4+2+2 = 16, més 8 de capçalera
            // de chunk = 24 després de "WAVE"; el total de capçalera és 44.)
            out.write(ascii("RIFF"))
            out.writeLE(0)
            out.write(ascii("WAVE"))
            out.write(ascii("fmt "))
            out.writeLE(16)                          // mida de la subcapçalera fmt (PCM)
            out.writeShortLE(1)                      // format: PCM
            out.writeShortLE(1)                      // canals: mono
            out.writeLE(sampleRate)                  // sample rate
            out.writeLE(sampleRate * 2)              // byte rate (16-bit mono)
            out.writeShortLE(2)                      // block align
            out.writeShortLE(16)                     // bits per sample
            out.write(ascii("data"))
            out.writeLE(pcm.size)
            out.write(pcm)
            // Retrocedeix i omple les mides reals (RIFF = 36 + dades; data = dades).
            out.seekLE(4, pcm.size + 36)
            out.seekLE(40, pcm.size)
        }
    }

    private fun ascii(s: String): ByteArray = s.toByteArray(Charsets.US_ASCII)

    private fun java.io.RandomAccessFile.writeLE(value: Int) {
        write(byteArrayOf(
            (value and 0xFF).toByte(),
            ((value ushr 8) and 0xFF).toByte(),
            ((value ushr 16) and 0xFF).toByte(),
            ((value ushr 24) and 0xFF).toByte()
        ))
    }

    private fun java.io.RandomAccessFile.writeShortLE(value: Int) {
        write(byteArrayOf(
            (value and 0xFF).toByte(),
            ((value ushr 8) and 0xFF).toByte()
        ))
    }

    private fun java.io.RandomAccessFile.seekLE(offset: Long, value: Int) {
        seek(offset)
        writeLE(value)
    }
}