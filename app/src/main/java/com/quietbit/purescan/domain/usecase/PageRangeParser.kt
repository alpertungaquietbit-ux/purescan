package com.quietbit.purescan.domain.usecase

import javax.inject.Inject

class PageRangeParser @Inject constructor() {

    /**
     * Parses a 1-based page specification like "1-3, 5, 8-9" against [totalPages]
     * and returns distinct, ordered 0-based page indices.
     */
    fun parseToZeroBasedIndices(rangeSpec: String, totalPages: Int): Result<List<Int>> {
        if (totalPages <= 0) {
            return Result.failure(IllegalArgumentException("Document has no pages"))
        }
        val cleaned = rangeSpec.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Page range cannot be empty"))
        }

        val result = linkedSetOf<Int>()
        val tokens = cleaned.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) {
            return Result.failure(IllegalArgumentException("No valid page numbers provided"))
        }

        for (token in tokens) {
            if (token.contains("-")) {
                val parts = token.split("-")
                if (parts.size != 2) {
                    return Result.failure(IllegalArgumentException("Invalid range token: $token"))
                }
                val start = parts[0].trim().toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Invalid page number in: $token"))
                val end = parts[1].trim().toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Invalid page number in: $token"))

                if (start < 1 || end < 1 || start > totalPages || end > totalPages || start > end) {
                    return Result.failure(
                        IllegalArgumentException("Range $start-$end out of bounds (1..$totalPages)")
                    )
                }
                for (page in start..end) {
                    result.add(page - 1)
                }
            } else {
                val page = token.toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Invalid page number: $token"))
                if (page < 1 || page > totalPages) {
                    return Result.failure(
                        IllegalArgumentException("Page $page out of bounds (1..$totalPages)")
                    )
                }
                result.add(page - 1)
            }
        }

        return Result.success(result.toList())
    }
}
