package com.ivy.data.db.entity

import androidx.annotation.Keep
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.ivy.base.kotlinxserilzation.KSerializerUUID
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

@Suppress("DataClassDefaultValues")
@Keep
@Serializable
@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @SerialName("name")
    val name: String,
    @SerialName("amount")
    val amount: Double,
    @SerialName("deadlineEpochDay")
    val deadlineEpochDay: Long? = null,
    @SerialName("accountId")
    @Serializable(with = KSerializerUUID::class)
    val accountId: UUID,

    /** Not shown any more. Kept for version 2.0, which reads the same backup. */
    @SerialName("color")
    val color: Int? = null,
    @SerialName("icon")
    val icon: String? = null,

    /** A goal from version 2.0 has the id of its account. Must stay after [accountId]. */
    @PrimaryKey
    @SerialName("id")
    @Serializable(with = KSerializerUUID::class)
    val id: UUID = accountId,
    /** In the currency of the account. Null until a goal from version 2.0 is filled. */
    @SerialName("saved")
    val saved: Double? = null,
    /** From 1, also the place of the coins in the jar. 0 until a goal from version 2.0 is filled. */
    @SerialName("orderNum")
    @ColumnInfo(defaultValue = "0")
    val orderNum: Int = 0,
)
