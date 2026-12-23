package com.ivy.data.db

/** Everything written inside [run] is saved together, or not at all when the block throws. */
fun interface DatabaseTransaction {
    suspend fun run(block: suspend () -> Unit)
}
