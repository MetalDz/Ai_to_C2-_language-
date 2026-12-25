package com.example.speech

/**
 * Buffers streaming AI text chunks and emits complete sentences immediately so TTS can start
 * speaking live replies before the full response finishes streaming.
 */
class SentenceStreamBuffer {
    private val pending = StringBuilder()

    fun append(fullAccumulatedText: String, alreadyEmittedLength: Int): Pair<List<String>, Int> {
        if (fullAccumulatedText.length <= alreadyEmittedLength) return emptyList<String>() to alreadyEmittedLength
        val delta = fullAccumulatedText.substring(alreadyEmittedLength)
        pending.append(delta)
        val emitted = mutableListOf<String>()

        while (true) {
            val cutIndex = findSentenceBoundary(pending)
            if (cutIndex == -1) break
            val sentence = pending.substring(0, cutIndex + 1).trim()
            pending.delete(0, cutIndex + 1)
            if (sentence.isNotBlank()) {
                emitted.add(sentence)
            }
        }
        return emitted to fullAccumulatedText.length
    }

    fun flushRemaining(): String? {
        val rest = pending.toString().trim()
        pending.clear()
        return rest.takeIf { it.isNotBlank() }
    }

    fun reset() {
        pending.clear()
    }

    private fun findSentenceBoundary(buffer: CharSequence): Int {
        // Avoid splitting very tiny prefixes like "1." or "Mr." prematurely.
        for (i in 0 until buffer.length) {
            val ch = buffer[i]
            val isHardTerminator = ch == '!' || ch == '?' || ch == '。' || ch == '！' || ch == '？' || ch == '\n'
            val isPeriodTerminator = ch == '.' && (i + 1 < buffer.length && buffer[i + 1].isWhitespace())
            if (isHardTerminator || isPeriodTerminator) {
                val candidate = buffer.subSequence(0, i + 1).toString().trim()
                if (candidate.length >= 12 || (ch == '\n' && candidate.length >= 4)) {
                    return i
                }
            }
        }
        return -1
    }
}
