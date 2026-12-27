package com.ivy.wallet.domain.data


@Suppress("MagicNumber")
enum class SortOrder(val orderNum: Int) {
    DEFAULT(0),
    BALANCE_AMOUNT(1),
    EXPENSES(2),
    ALPHABETICAL(3),
    FREQUENT(4);

    companion object {
        fun from(orderNum: Int): SortOrder {
            return values().firstOrNull { it.orderNum == orderNum } ?: DEFAULT
        }
    }
}
