package com.ivy.data.model

import java.util.UUID

private const val OpeningUuid = 8
private const val VersionMask = 0xF000L
private const val VersionBits = 12

/** The id of the transaction that holds what was in [account] before its first transaction. */
fun openingId(account: AccountId): TransactionId {
    val hash = UUID.nameUUIDFromBytes("opening:${account.value}".toByteArray())
    val bits = hash.mostSignificantBits and VersionMask.inv() or (OpeningUuid.toLong() shl VersionBits)
    return TransactionId(UUID(bits, hash.leastSignificantBits))
}

/**
 * An opening balance counts in balances only: it is no income, no expense and in no list.
 * Found by the version and not by [openingId], because a restore can change the id of an account.
 */
val TransactionId.isOpening: Boolean get() = value.version() == OpeningUuid
