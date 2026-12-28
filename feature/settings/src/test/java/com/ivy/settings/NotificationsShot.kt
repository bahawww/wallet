package com.ivy.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.testing.junit.testparameterinjector.TestParameter
import com.google.testing.junit.testparameterinjector.TestParameterInjector
import com.ivy.legacy.ui.kit.NotificationKind
import com.ivy.settings.notifications.NotificationAccess
import com.ivy.settings.notifications.NotificationsState
import com.ivy.settings.notifications.NotificationsUi
import com.ivy.ui.R
import com.ivy.ui.kit.component.KitTile
import com.ivy.ui.kit.frame.ConfirmPopup
import com.ivy.ui.kit.model.TileUi
import com.ivy.ui.testing.kit.KitFrame
import com.ivy.ui.testing.kit.KitShot
import kotlinx.collections.immutable.persistentSetOf
import org.junit.Test
import org.junit.runner.RunWith

/** The pictures `notif-*` of docs/wallet-3/gambar. */
@RunWith(TestParameterInjector::class)
class NotificationsShot : KitShot() {

    private val none = NotificationsState(persistentSetOf(), minute = 1200)
    private val three = NotificationsState(
        persistentSetOf(NotificationKind.Daily, NotificationKind.Bills, NotificationKind.Budget),
        minute = 1200,
    )
    private val allowed = NotificationAccess(isAllowed = true, mutedKinds = persistentSetOf())
    private val refused = NotificationAccess(isAllowed = false, mutedKinds = persistentSetOf())

    private fun notifications(
        picture: String,
        frame: KitFrame,
        state: NotificationsState = none,
        access: NotificationAccess = allowed,
        isPickingTime: Boolean = false,
        popup: Int? = null,
    ): Unit = shot(picture = picture, frame = frame) {
        NotificationsUi(
            state = state,
            access = access,
            onTap = { _, _ -> },
            onTime = {},
            onBack = {},
            isPickingTimeAtStart = isPickingTime,
        )
        if (popup != null) Popup(popup)
    }

    /** The popup of `rememberNotificationAsk`, which only the phone can open. */
    @Composable
    private fun Popup(title: Int) {
        val isBlocked = title == R.string.k3_notif_blocked_title
        ConfirmPopup(
            title = stringResource(title),
            confirm = stringResource(
                if (isBlocked) R.string.k3_common_open_settings else R.string.k3_notif_allow
            ),
            onConfirm = {},
            onDismiss = {},
            text = stringResource(
                if (isBlocked) R.string.k3_notif_why_bills else R.string.k3_notif_why_daily
            ),
            cancel = stringResource(R.string.k3_notif_later),
            item = { KitTile(TileUi.Icon(R.drawable.kit_bell), size = 60.dp) },
        )
    }

    @Test
    fun notif(@TestParameter("L", "D", "K") frame: KitFrame): Unit =
        notifications("notif", frame, if (frame == KitFrame.L) none else three)

    @Test
    fun time(): Unit = notifications(
        picture = "notif-jam",
        frame = KitFrame.L,
        state = none.copy(on = persistentSetOf(NotificationKind.Daily)),
        isPickingTime = true,
    )

    @Test
    fun ask(): Unit = notifications(
        picture = "notif-izin",
        frame = KitFrame.L,
        access = refused,
        popup = R.string.k3_notif_allow_title,
    )

    @Test
    fun blocked(): Unit = notifications(
        picture = "notif-blokir",
        frame = KitFrame.D,
        access = refused,
        popup = R.string.k3_notif_blocked_title,
    )
}
