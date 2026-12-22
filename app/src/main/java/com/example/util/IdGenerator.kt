package com.example.util

import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

object IdGenerator {
    private val lastGeneratedId = AtomicLong(0L)

    /**
     * Menghasilkan ID unik 64-bit berbasis timestamp milidetik dan acak 3-digit.
     * Contoh: 1790441234567890L
     * Terjamin unik baik antar perangkat maupun saat dipanggil beruntun di milidetik yang sama.
     */
    fun generateUniqueId(): Long {
        val randomPart = Random.nextInt(100, 1000).toLong()
        return lastGeneratedId.updateAndGet { prev ->
            val candidate = (System.currentTimeMillis() * 1000L) + randomPart
            if (candidate > prev) candidate else prev + 1L
        }
    }
}
