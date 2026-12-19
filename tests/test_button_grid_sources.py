"""Regression guards for the shared action grid, borders, and terminal shell."""
from pathlib import Path
import re
import unittest

UI = Path(__file__).resolve().parents[1] / "app/src/main/java/com/karuhundeveloper/androidvps/ui"


class ButtonGridSources(unittest.TestCase):
    def test_grid_preserves_equal_cell_width_and_uses_font_scale(self):
        content = (UI / "Components.kt").read_text()
        grid = content.split("internal fun ActionRow", 1)[1].split("private fun actionBorder", 1)[0]
        self.assertIn("density.fontScale.coerceAtLeast(1f)", grid)
        self.assertIn("columns == 3 && constraints.maxWidth >= 3 * minTriplePx + 2 * gapPx -> 3", grid)
        self.assertIn("constraints.maxWidth >= 2 * minPairPx + gapPx -> 2", grid)
        self.assertIn("else -> 1", grid)
        self.assertIn("maxItemsInEachRow = if (actualColumns == 0) Int.MAX_VALUE else actualColumns", grid)
        self.assertIn("Modifier.width(cell.width)", content)
        self.assertIn("columns: Int = 0", grid)
        self.assertIn("Modifier.fillMaxRowHeight()", grid)
        self.assertNotIn("horizontalScroll", grid)

    def test_app_buttons_share_borders_and_48dp_target(self):
        for screen in (UI / "screens").glob("*.kt"):
            with self.subTest(screen=screen.name):
                # File Manager's secondary tools deliberately use a quiet native IconButton.
                pattern = r"(?<!\w)(TextButton|Button)\(" if screen.name == "FilesScreen.kt" else r"(?<!\w)(TextButton|Button|IconButton)\("
                self.assertNotRegex(screen.read_text(), pattern)
        component = (UI / "Components.kt").read_text()
        self.assertIn("border = actionBorder(enabled", component)
        self.assertIn("selectedBorderWidth = 1.dp", component)
        self.assertIn("sizeIn(minWidth = 48.dp, minHeight = 48.dp)", component)

    def test_terminal_has_two_rows_before_native_viewport(self):
        source = (UI / "screens/TerminalScreen.kt").read_text()
        toolbar = source.split("val status = when", 1)[1].split("AndroidView(", 1)[0]
        self.assertEqual(2, len(re.findall(r"^ {12}Row\(", toolbar, flags=re.M)))
        self.assertIn(".border(BorderStroke(1.dp, palette.line), shellShape)", source)
        self.assertIn("TerminalToolbarButton(", toolbar)
        self.assertIn("native.attachSession(session)", source)
        self.assertIn("mainKeys.chunked(perPage) + otherKeys.chunked(perPage)", source)
        self.assertIn("val scrollFallback = if (slots < 5)", source)
