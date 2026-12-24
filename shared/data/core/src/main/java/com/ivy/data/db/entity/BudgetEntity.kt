package com.ivy.data.db.entity

import androidx.annotation.Keep
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.ivy.base.kotlinxserilzation.KSerializerUUID
import com.ivy.data.model.IntervalType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.*

@Suppress("DataClassDefaultValues")
@Keep
@Serializable
@Entity(tableName = "budgets")
data class BudgetEntity(
    @SerialName("name")
    val name: String,
    @SerialName("amount")
    val amount: Double,

    @SerialName("categoryIdsSerialized")
    val categoryIdsSerialized: String?,
    @SerialName("accountIdsSerialized")
    val accountIdsSerialized: String?,

    @Deprecated("Obsolete field used for cloud sync. Can't be deleted because of backwards compatibility")
    @SerialName("isSynced")
    val isSynced: Boolean = false,
    @Deprecated("Obsolete field used for cloud sync. Can't be deleted because of backwards compatibility")
    @SerialName("isDeleted")
    val isDeleted: Boolean = false,

    @SerialName("orderId")
    val orderId: Double,

    /** [IntervalType.WEEK] or [IntervalType.MONTH]. */
    @SerialName("period")
    @ColumnInfo(defaultValue = "MONTH")
    val period: IntervalType = IntervalType.MONTH,
    /** The first day of the period from which the unspent rest is carried over. Null when it is off. */
    @SerialName("rolloverSince")
    val rolloverSince: Long? = null,
    /** What was already carried into the period that starts at [rolloverSince]. */
    @SerialName("rolloverBase")
    @ColumnInfo(defaultValue = "0")
    val rolloverBase: Double = 0.0,

    @PrimaryKey
    @SerialName("id")
    @Serializable(with = KSerializerUUID::class)
    val id: UUID = UUID.randomUUID()
)
