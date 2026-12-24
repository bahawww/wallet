package com.ivy.data.db.entity

import androidx.annotation.Keep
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

    /** An account has at most one goal. */
    @PrimaryKey
    @SerialName("accountId")
    @Serializable(with = KSerializerUUID::class)
    val accountId: UUID,

    /** Null for a goal that was saved before goals had a color. */
    @SerialName("color")
    val color: Int? = null,
    @SerialName("icon")
    val icon: String? = null
)
