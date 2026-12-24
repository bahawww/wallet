package com.ivy.widget.templates

import com.ivy.base.model.TransactionType
import com.ivy.domain.usecase.template.Template
import com.ivy.legacy.utils.formatAmounts
import kotlinx.serialization.Serializable

/** What the widget shows, kept by Glance while the app does not run. */
@Serializable
internal data class TemplatesWidgetState(
    val rows: List<TemplateRow>,
    /** Null shows the title. */
    val message: String?,
    /** The entry that "Undo" next to the message removes. */
    val undoId: String?,
    val recorded: RecordedTemplate?,
)

/** The template of the message, and how many times in a row it was recorded. */
@Serializable
internal data class RecordedTemplate(val templateId: String, val times: Int)

internal fun RecordedTemplate?.andNow(templateId: String): RecordedTemplate =
    RecordedTemplate(templateId, times = if (this?.templateId == templateId) times + 1 else 1)

@Serializable
internal data class TemplateRow(
    val id: String,
    val name: String,
    val detail: String,
    val type: TransactionType,
    val categoryIcon: String?,
    val categoryColor: Int?,
)

internal fun templateRow(template: Template, name: String, hideAmount: Boolean): TemplateRow =
    TemplateRow(
        id = template.entity.id.toString(),
        name = name,
        detail = listOfNotNull(
            template.formatAmounts().takeUnless { hideAmount },
            listOfNotNull(template.account, template.toAccount)
                .joinToString(separator = " \u2192 ") { it.name.value }
                .takeIf { it.isNotEmpty() }
        ).joinToString(separator = " \u00B7 "),
        type = template.entity.type,
        categoryIcon = template.category?.icon?.id,
        categoryColor = template.category?.color?.value,
    )
