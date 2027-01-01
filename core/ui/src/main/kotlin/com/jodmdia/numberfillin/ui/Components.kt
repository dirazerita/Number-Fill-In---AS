package com.jodmdia.numberfillin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

/** Title line of a page: a heading between the back arrow and the page's own actions, closed by a thin rule. */
@Composable
fun PageHeader(
    title: String,
    backLabel: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Column(modifier.fillMaxWidth().background(Page.colors.paper)) {
        Row(
            Modifier
                .windowInsetsPadding(
                    WindowInsets.systemBars.union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                )
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconAction(PageIcons.Back, backLabel, onBack)
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 6.dp).semantics { heading() },
            )
            actions()
        }
        HorizontalDivider(color = Page.colors.ink, thickness = 1.5.dp)
        HorizontalDivider(Modifier.padding(top = 2.dp), color = Page.colors.rule)
    }
}

@Composable
fun IconAction(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    IconButton(onClick, modifier.size(48.dp), enabled = enabled) {
        Icon(icon, contentDescription = label, Modifier.size(26.dp))
    }
}

@Composable
fun SectionHeading(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp)) {
        Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        HorizontalDivider(Modifier.padding(top = 6.dp), color = Page.colors.ink)
    }
}

/** Main action of a page. */
@Composable
fun InkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.buttonColors(containerColor = Page.colors.ink, contentColor = Page.colors.paper),
    ) { Text(text, textAlign = TextAlign.Center) }
}

@Composable
fun PaperButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 52.dp),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.5.dp, Page.colors.ink),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Page.colors.ink),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, Modifier.size(22.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(text, textAlign = TextAlign.Center)
    }
}

/** A framed piece of paper that reacts to a tap. */
@Composable
fun PaperCard(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = Page.colors.sheet,
        contentColor = Page.colors.ink,
        border = BorderStroke(1.dp, Page.colors.softInk),
        content = content,
    )
}

/** A line of a table of contents: text, a value on the right, and a thin rule below. */
@Composable
fun ContentsRow(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    icon: ImageVector? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .sizeIn(minHeight = 56.dp)
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, contentDescription = null, Modifier.size(26.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                if (detail != null) {
                    Text(detail, style = MaterialTheme.typography.bodyMedium, color = Page.colors.softInk)
                }
            }
            trailing()
        }
        HorizontalDivider(color = Page.colors.rule)
    }
}

@Preview
@Composable
private fun ComponentsPreview() {
    FillInTheme {
        Column(Modifier.background(Page.colors.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PageHeader("Library", "Back", {})
            SectionHeading("13 × 13")
            ContentsRow("Puzzle 12", detail = "Solved", icon = PageIcons.Check, onClick = {}) { Text("7:42") }
            InkButton("Next puzzle", {})
            PaperButton("Print", {}, icon = PageIcons.Print)
            Box(Modifier.size(4.dp))
        }
    }
}

@Preview
@Composable
private fun IconsPreview() {
    FillInTheme {
        Row(Modifier.background(Page.colors.paper)) {
            listOf(PageIcons.Undo, PageIcons.Redo, PageIcons.Pencil, PageIcons.Hint, PageIcons.Erase, PageIcons.Zoom, PageIcons.Help)
                .forEach { IconAction(it, it.name, {}) }
        }
    }
}
