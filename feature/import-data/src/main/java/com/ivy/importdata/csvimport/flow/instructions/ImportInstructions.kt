package com.ivy.importdata.csvimport.flow.instructions

import androidx.annotation.DrawableRes
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.plus
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ivy.importdata.csvimport.flow.ImportSteps
import com.ivy.legacy.domain.deprecated.logic.csv.model.ImportType
import com.ivy.legacy.rootScreen
import com.ivy.navigation.navigation
import com.ivy.ui.R
import com.ivy.importdata.csvimport.flow.ImportFrame
import com.ivy.ui.component.GroupTitle
import com.ivy.ui.component.GroupedListItem
import com.ivy.ui.component.ShapedIcon
import com.ivy.ui.component.groupedListItemColors

@ExperimentalFoundationApi
@Composable
fun ImportInstructions(
    hasSkip: Boolean,
    importType: ImportType,

    onSkip: () -> Unit,
    onUploadClick: () -> Unit,
) {
    val nav = navigation()
    ImportFrame(
        title = stringResource(R.string.how_to_import),
        onBack = { nav.onBackPressed() },
        onSkip = if (hasSkip) onSkip else null
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = innerPadding + PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                App(importType = importType)
            }

            item {
                GroupTitle(stringResource(R.string.steps))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    importType.ImportSteps(onUploadClick = onUploadClick)
                }
            }
        }
    }
}

@Composable
fun VideoArticleRow(
    videoUrl: String?,
    articleUrl: String?
) {
    val rootScreen = rootScreen()

    if (videoUrl != null) {
        InstructionButton(
            icon = R.drawable.ic_import_video,
            caption = stringResource(R.string.how_to),
            text = stringResource(R.string.video)
        ) {
            rootScreen.openUrlInBrowser(videoUrl)
        }
    }

    if (articleUrl != null) {
        InstructionButton(
            icon = R.drawable.ic_import_web,
            caption = stringResource(R.string.how_to),
            text = stringResource(R.string.article)
        ) {
            rootScreen.openUrlInBrowser(articleUrl)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InstructionButton(
    @DrawableRes icon: Int?,
    caption: String,
    text: String,

    onClick: () -> Unit
) {
    GroupedListItem(
        index = 0,
        count = 1,
        onClick = onClick,
        colors = groupedListItemColors(MaterialTheme.colorScheme.surfaceContainerHigh),
        leading = icon?.let { { ShapedIcon(it) } },
        supporting = { Text(text = caption) }
    ) {
        Text(text = text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun InstructionStep(
    number: Int,
    title: String,
    description: String? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.size(32.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = number.toString(),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Text(
                    modifier = Modifier.weight(1f),
                    text = title,
                    style = MaterialTheme.typography.titleMediumEmphasized
                )
            }

            if (description != null) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            content()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UploadFileStep(
    stepNumber: Int,
    text: String = stringResource(R.string.upload_csv_file),
    btnTitle: String = text,
    onUploadClick: () -> Unit
) {
    InstructionStep(
        number = stepNumber,
        title = text
    ) {
        Button(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp),
            shapes = ButtonDefaults.shapes(),
            onClick = onUploadClick
        ) {
            Icon(
                modifier = Modifier.size(18.dp),
                painter = painterResource(R.drawable.ic_upload),
                contentDescription = null
            )
            Spacer(Modifier.size(8.dp))
            Text(text = btnTitle)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun App(
    importType: ImportType
) {
    val rootScreen = rootScreen()
    val appId = importType.appId()

    GroupedListItem(
        index = 0,
        count = 1,
        onClick = { appId?.let(rootScreen::openGooglePlayAppPage) },
        leading = {
            Image(
                modifier = Modifier
                    .size(48.dp)
                    .clip(MaterialTheme.shapes.medium),
                painter = painterResource(importType.logo()),
                contentDescription = null
            )
        },
        trailing = appId?.let {
            {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null
                )
            }
        }
    ) {
        Text(text = importType.listName(), style = MaterialTheme.typography.titleMediumEmphasized)
    }
}
